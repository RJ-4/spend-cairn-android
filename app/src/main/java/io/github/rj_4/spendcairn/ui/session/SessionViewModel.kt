package io.github.rj_4.spendcairn.ui.session

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.rj_4.spendcairn.data.Account
import io.github.rj_4.spendcairn.data.AccountApi
import io.github.rj_4.spendcairn.data.AccountRepository
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.AuthApi
import io.github.rj_4.spendcairn.data.AuthRepository
import io.github.rj_4.spendcairn.data.CredentialManagerState
import io.github.rj_4.spendcairn.data.CredentialState
import io.github.rj_4.spendcairn.data.GoogleSignIn
import io.github.rj_4.spendcairn.data.GoogleSignInResult
import io.github.rj_4.spendcairn.data.HttpAccountRepository
import io.github.rj_4.spendcairn.data.HttpAuthRepository
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.data.apiClient
import io.github.rj_4.spendcairn.data.keystoreTokenStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Holds the session: whether the user is in, and if not, what stands in the way. It starts by
 * itself. While one action runs, further ones are ignored, so a double tap does nothing twice.
 *
 * @property auth logs in and out.
 * @property accounts reads the account and the privacy notice.
 * @property credentials what the phone remembers about the Google sign-in.
 */
class SessionViewModel(
    private val auth: AuthRepository,
    private val accounts: AccountRepository,
    private val credentials: CredentialState,
) : ViewModel() {
    private val mutableState = MutableStateFlow<SessionState>(SessionState.Loading)

    /** Where the user is now. */
    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    private var action: Job? = null

    init {
        retry()
    }

    /**
     * Starts again from the stored token, for the Retry button.
     *
     * Throws no exceptions.
     */
    fun retry() = act {
        mutableState.value = SessionState.Loading
        start()
    }

    /**
     * Logs in, for the "Continue with Google" button. Nothing happens unless the login screen is
     * shown. Tapping it also confirms the age and accepts the notice, as the screen says.
     *
     * Throws no exceptions.
     *
     * @param google Google sign-in for the activity that shows the button.
     */
    fun continueWithGoogle(google: GoogleSignIn) = act { logIn(google) }

    /**
     * Accepts the notice that is shown, for the button of the notice screen. That screen must also
     * say that accepting confirms an age of 18 or older.
     *
     * Throws no exceptions.
     */
    fun acceptNotice() = act { accept() }

    /**
     * Ends the session on the server and on the phone. It is also how a user does not accept the
     * notice.
     *
     * Throws no exceptions.
     */
    fun logOut() = act {
        mutableState.value = SessionState.Loading
        auth.logOut()
        credentials.clear()
        showLogin()
    }

    /**
     * Goes back to the login screen from "not open", for another Google account.
     *
     * Throws no exceptions.
     */
    fun useAnotherAccount() = act {
        mutableState.value = SessionState.Loading
        auth.forgetSession()
        credentials.clear()
        showLogin()
    }

    /**
     * Runs one action, unless another one is still running.
     *
     * Throws no exceptions.
     *
     * @param block the action.
     */
    private fun act(block: suspend () -> Unit) {
        if (action?.isActive == true) return
        action = viewModelScope.launch { block() }
    }

    /**
     * Shows the login screen without a stored token, and otherwise asks the server who it is.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun start() {
        if (!auth.hasSession()) {
            showLogin()
            return
        }
        when (val answer = accounts.me()) {
            is ApiResult.Success -> enter(answer.value)
            is ApiResult.Failure -> show(answer.failure)
        }
    }

    /**
     * Lets the user in, or asks to accept the current notice first. This never accepts by itself.
     *
     * @param account the logged-in user.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun enter(account: Account) {
        if (account.noticeVersion == null || account.acceptedNoticeVersion == account.noticeVersion) {
            mutableState.value = SessionState.LoggedIn(account.displayName)
        } else {
            showNotice()
        }
    }

    /**
     * Gets the current notice. A notice without a title or without text is a failure, so that it
     * is never shown, linked to or accepted.
     *
     * @return the notice, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun loadNotice(): ApiResult<Notice> {
        val answer = accounts.notice()
        val empty = answer is ApiResult.Success &&
            (answer.value.title.isBlank() || answer.value.paragraphs.all { it.isBlank() })
        return if (empty) ApiResult.Failure(ApiFailure.Other(null)) else answer
    }

    /**
     * Loads the notice and shows the login screen with it. Without the notice the screen is still
     * shown, unless there is no connection or the app is too old.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun showLogin() {
        when (val answer = loadNotice()) {
            is ApiResult.Success -> mutableState.value = SessionState.LoggedOut(answer.value)
            is ApiResult.Failure -> when (answer.failure) {
                ApiFailure.NoConnection, is ApiFailure.UpdateRequired -> show(answer.failure)
                else -> mutableState.value = SessionState.LoggedOut(notice = null)
            }
        }
    }

    /**
     * Loads the notice and shows the screen that asks to accept it.
     *
     * @param problem why the screen is shown again, or `null`.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun showNotice(problem: ApiFailure? = null) {
        when (val answer = loadNotice()) {
            is ApiResult.Success ->
                mutableState.value = SessionState.NoticeRequired(answer.value, problem = problem)
            is ApiResult.Failure -> when (answer.failure) {
                // Asking for the notice again would go round in circles.
                ApiFailure.NoticeRequired, ApiFailure.NoticeOutdated ->
                    mutableState.value = SessionState.Unavailable(answer.failure)
                else -> show(answer.failure)
            }
        }
    }

    /**
     * Shows the screen that belongs to a failure. A session that is over is deleted.
     *
     * @param failure why a call did not succeed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun show(failure: ApiFailure) {
        when (failure) {
            ApiFailure.Unauthenticated -> {
                auth.forgetSession()
                showLogin()
            }
            ApiFailure.NoticeRequired -> showNotice()
            // The new text is loaded first, and the screen says that it changed.
            ApiFailure.NoticeOutdated -> showNotice(failure)
            ApiFailure.NotOpen -> mutableState.value = SessionState.NotOpen
            ApiFailure.NoConnection -> mutableState.value = SessionState.NoConnection
            is ApiFailure.UpdateRequired ->
                mutableState.value = SessionState.UpdateRequired(failure.minimumVersion)
            is ApiFailure.RateLimited, is ApiFailure.Other ->
                mutableState.value = SessionState.Unavailable(failure)
        }
    }

    /**
     * Gets a one-time value, lets the user choose an account, and logs in with it.
     *
     * @param google Google sign-in for the activity that shows the button.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun logIn(google: GoogleSignIn) {
        val screen = mutableState.value as? SessionState.LoggedOut ?: return
        mutableState.value = screen.copy(signingIn = true, problem = null)
        val nonce = when (val answer = auth.newNonce()) {
            is ApiResult.Success -> answer.value
            is ApiResult.Failure -> return loginFailed(screen, answer.failure)
        }
        when (val chosen = google.idToken(nonce)) {
            GoogleSignInResult.Cancelled ->
                mutableState.value = screen.copy(signingIn = false, problem = null)
            GoogleSignInResult.Failed ->
                mutableState.value = screen.copy(signingIn = false, problem = LoginProblem.Google)
            is GoogleSignInResult.IdToken -> when (val answer = auth.logIn(chosen.idToken)) {
                is ApiResult.Success -> enterAfterLogin(screen.notice)
                is ApiResult.Failure -> loginFailed(screen, answer.failure)
            }
        }
    }

    /**
     * Stays on the login screen with the problem, or shows the screen that belongs to it.
     *
     * @param screen the login screen as it was.
     * @param failure why the login did not work.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun loginFailed(screen: SessionState.LoggedOut, failure: ApiFailure) {
        when (failure) {
            ApiFailure.NoConnection, ApiFailure.NotOpen, is ApiFailure.UpdateRequired -> show(failure)
            else -> mutableState.value =
                screen.copy(signingIn = false, problem = LoginProblem.Server(failure))
        }
    }

    /**
     * Lets the user in directly after the tap on "Continue with Google". Only here, and only for a
     * user who never accepted a notice, the notice that the login screen linked to is accepted
     * without asking again.
     *
     * @param notice the notice of the login screen, or `null` if it was not loaded.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun enterAfterLogin(notice: Notice?) {
        val account = when (val answer = accounts.me()) {
            is ApiResult.Success -> answer.value
            is ApiResult.Failure -> return show(answer.failure)
        }
        if (notice == null || account.noticeVersion == null || account.acceptedNoticeVersion != null) {
            enter(account)
            return
        }
        when (val answer = accounts.acceptNotice(notice.version)) {
            is ApiResult.Success -> mutableState.value = SessionState.LoggedIn(account.displayName)
            is ApiResult.Failure ->
                acceptanceFailed(SessionState.NoticeRequired(notice), answer.failure)
        }
    }

    /**
     * Sends the acceptance of the notice that is shown. Nothing happens on another screen.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun accept() {
        val screen = mutableState.value as? SessionState.NoticeRequired ?: return
        mutableState.value = screen.copy(accepting = true, problem = null)
        when (val answer = accounts.acceptNotice(screen.notice.version)) {
            is ApiResult.Success -> start()
            is ApiResult.Failure -> acceptanceFailed(screen, answer.failure)
        }
    }

    /**
     * Shows the notice screen with the problem, so that the user can tap again, or the screen
     * that belongs to the failure.
     *
     * @param screen the notice screen to stay on.
     * @param failure why the acceptance was not recorded.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun acceptanceFailed(screen: SessionState.NoticeRequired, failure: ApiFailure) {
        when (failure) {
            is ApiFailure.RateLimited, is ApiFailure.Other ->
                mutableState.value = screen.copy(accepting = false, problem = failure)
            else -> show(failure)
        }
    }

    /** Creates this ViewModel for the real app. */
    companion object {
        /**
         * Makes the factory that Android uses to create the ViewModel.
         *
         * Throws no exceptions.
         *
         * @param context any context of the app. Only the application context is kept.
         * @param serverUrl address of the server, ending with `/`.
         * @param appVersion version name of the app.
         * @return a factory. It throws [IllegalArgumentException] when it creates the ViewModel if
         *   the address is not valid.
         */
        fun factory(
            context: Context,
            serverUrl: String,
            appVersion: String,
        ): ViewModelProvider.Factory {
            val app = context.applicationContext
            return viewModelFactory {
                initializer {
                    val tokens = keystoreTokenStore(app)
                    val client = apiClient(serverUrl, appVersion, tokens)
                    SessionViewModel(
                        HttpAuthRepository(client.create(AuthApi::class.java), tokens),
                        HttpAccountRepository(client.create(AccountApi::class.java)),
                        CredentialManagerState(app),
                    )
                }
            }
        }
    }
}
