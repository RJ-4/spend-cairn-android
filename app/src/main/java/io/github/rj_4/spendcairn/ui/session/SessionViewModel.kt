package io.github.rj_4.spendcairn.ui.session

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.createSavedStateHandle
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
import io.github.rj_4.spendcairn.data.CollectionApi
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.CredentialManagerState
import io.github.rj_4.spendcairn.data.CredentialState
import io.github.rj_4.spendcairn.data.ExpenseApi
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.GoogleSignIn
import io.github.rj_4.spendcairn.data.GoogleSignInResult
import io.github.rj_4.spendcairn.data.HttpAccountRepository
import io.github.rj_4.spendcairn.data.HttpAuthRepository
import io.github.rj_4.spendcairn.data.HttpCollectionRepository
import io.github.rj_4.spendcairn.data.HttpExpenseRepository
import io.github.rj_4.spendcairn.data.HttpProfileRepository
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.data.PaymentModeStore
import io.github.rj_4.spendcairn.data.ProfileRepository
import io.github.rj_4.spendcairn.data.apiClient
import io.github.rj_4.spendcairn.data.keystoreTokenStore
import io.github.rj_4.spendcairn.data.paymentModeStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Key in the saved state of the session. It is there while a deletion of the account was sent and
 * its outcome is not known.
 */
private const val DELETION_KEY = "deletionUnknown"

/**
 * Holds the session: whether the user is in, and if not, what stands in the way. It starts by
 * itself. While one action runs, further ones are ignored, so a double tap does nothing twice.
 *
 * @property auth logs in and out.
 * @property accounts reads and deletes the account, and reads the privacy notice.
 * @property expenses the expenses, for the signed-in screens. Its session failures leave those
 *   screens.
 * @property profiles the profile, for the signed-in screens. A new display name is shown at once,
 *   and its session failures leave those screens.
 * @property collections the collections, for the signed-in screens. Its session failures leave
 *   those screens.
 * @property drafts saved state of the signed-in screens, such as typed text and the chosen tab,
 *   which is there again if Android ends the process. It is emptied when the session ends, so that
 *   another account never sees it.
 * @property paymentModes the last used payment mode that the phone keeps. It is forgotten when
 *   the session ends, for the same reason.
 * @property credentials what the phone remembers about the Google sign-in.
 */
class SessionViewModel(
    private val auth: AuthRepository,
    private val accounts: AccountRepository,
    val expenses: ExpenseRepository,
    val profiles: ProfileRepository,
    val collections: CollectionRepository,
    val drafts: SavedStateHandle,
    private val paymentModes: PaymentModeStore,
    private val credentials: CredentialState,
) : ViewModel() {
    private val mutableState = MutableStateFlow<SessionState>(SessionState.Loading)

    /** Where the user is now. */
    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    private val mutableDeletion = MutableStateFlow(Deletion.IDLE)

    /** How far the deletion of the account is (PROF-3). */
    val deletion: StateFlow<Deletion> = mutableDeletion.asStateFlow()

    /**
     * Holds the ViewModels of the signed-in screens. They are cleared as soon as the user is no
     * longer in, so that another account on the same phone never sees what they held.
     */
    val signedIn: ViewModelStoreOwner = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    /** Where the user is now, for changes. Every change of [state] goes through it. */
    private var current: SessionState
        get() = mutableState.value
        set(next) {
            val entering = mutableState.value !is SessionState.LoggedIn
            mutableState.value = next
            if (next !is SessionState.LoggedIn) {
                signedIn.viewModelStore.clear()
                mutableDeletion.value = Deletion.IDLE
            } else if (entering && deletionUnknown()) {
                // Such as after Android ended the process while the deletion was sent.
                mutableDeletion.value = Deletion.NO_ANSWER
            }
        }

    private var action: Job? = null

    /** The token that was stored when this session started. */
    private var sessionToken: String? = null

    /** What the next login screen says about a deleted account. */
    private var farewell: Farewell? = null

    init {
        viewModelScope.launch {
            merge(
                expenses.sessionFailures,
                profiles.sessionFailures,
                collections.sessionFailures,
            ).collect { sessionFailed(it) }
        }
        viewModelScope.launch { profiles.names.collect { renamed(it) } }
        retry()
    }

    /** Clears the signed-in ViewModels with this one. Throws no exceptions. */
    override fun onCleared() = signedIn.viewModelStore.clear()

    /**
     * Starts again from the stored token, for the Retry button.
     *
     * Throws no exceptions.
     */
    fun retry() = act {
        current = SessionState.Loading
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
        current = SessionState.Loading
        auth.logOut()
        credentials.clear()
        showLogin()
    }

    /**
     * Deletes the account with all its data, and then forgets the user on the phone as a logout
     * does (PROF-3). [deletion] says how far it is. Nothing happens when the user is not in, or
     * while another action runs, so it is never sent twice at once.
     *
     * The call is finished also when the activity is closed, so that a deleted account does not
     * stay on the phone.
     *
     * Throws no exceptions.
     */
    fun deleteAccount() {
        if (current !is SessionState.LoggedIn) return
        act {
            mutableDeletion.value = Deletion.SENDING
            withContext(NonCancellable) { sendDeletion() }
        }
    }

    /**
     * Forgets why the last deletion did not work, when its screen is closed. It does nothing while
     * one is being sent.
     *
     * Throws no exceptions.
     */
    fun dismissDeletion() {
        if (mutableDeletion.value != Deletion.SENDING) mutableDeletion.value = Deletion.IDLE
    }

    /**
     * Goes back to the login screen from "not open", for another Google account.
     *
     * Throws no exceptions.
     */
    fun useAnotherAccount() = act {
        current = SessionState.Loading
        auth.forgetSession()
        credentials.clear()
        showLogin()
    }

    /**
     * Leaves the signed-in screens for a failure that they got and that concerns the session: it
     * is over, the privacy notice has to be accepted, or the app is too old. It does nothing when
     * the user is not in, such as for a late answer after a logout.
     *
     * Throws no exceptions.
     *
     * @param failure why the call did not succeed.
     */
    private fun sessionFailed(failure: ApiFailure) {
        if (current !is SessionState.LoggedIn) return
        act { leave(failure) }
    }

    /**
     * Sends the deletion with the token of this session and acts on the answer. Nothing is sent,
     * and no token removed, when the phone holds another one by now.
     *
     * A 401 means that the account is gone or the session is over. Without a 204 the server may
     * have deleted the account all the same, so it is asked who is logged in: a 401 then ends the
     * session. It is said that nothing was deleted only when that is known.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun sendDeletion() {
        val token = sessionToken
        if (token == null || auth.token() != token) return startAgain()
        val unknownBefore = deletionUnknown()
        drafts[DELETION_KEY] = true
        val failure = (accounts.delete(token) as? ApiResult.Failure)?.failure
        if (auth.token() != token) return startAgain()
        when (failure) {
            null -> {
                drafts.remove<Boolean>(DELETION_KEY)
                farewell = Farewell.DELETED
                leave(ApiFailure.Unauthenticated)
            }
            ApiFailure.Unauthenticated -> leave(failure)
            // Refused before anything was done, so only an earlier try can have deleted.
            ApiFailure.NoticeRequired, is ApiFailure.UpdateRequired -> {
                if (!unknownBefore) drafts.remove<Boolean>(DELETION_KEY)
                leave(failure)
            }
            is ApiFailure.RateLimited -> if (unknownBefore) {
                mutableDeletion.value = Deletion.FAILED
            } else {
                drafts.remove<Boolean>(DELETION_KEY)
                mutableDeletion.value = Deletion.TOO_MANY_TRIES
            }
            else -> askWhetherDeleted(token, failure)
        }
    }

    /**
     * Asks who is logged in after a deletion that was not confirmed.
     *
     * @param token the token of this session.
     * @param failure why the deletion was not confirmed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun askWhetherDeleted(token: String, failure: ApiFailure) {
        val account = accounts.me()
        if (auth.token() != token) return startAgain()
        // An answer with a code of the server's own, not one from in front of it or none.
        val answered = failure != ApiFailure.NoConnection && failure != ApiFailure.Other(null)
        when {
            account == ApiResult.Failure(ApiFailure.Unauthenticated) ->
                leave(ApiFailure.Unauthenticated)
            answered && account is ApiResult.Success -> {
                drafts.remove<Boolean>(DELETION_KEY)
                mutableDeletion.value = Deletion.NOT_DELETED
            }
            failure == ApiFailure.NoConnection -> mutableDeletion.value = Deletion.NO_ANSWER
            else -> mutableDeletion.value = Deletion.FAILED
        }
    }

    /**
     * Says whether a deletion was sent whose outcome is not known.
     *
     * Throws no exceptions.
     *
     * @return whether the account may be deleted.
     */
    private fun deletionUnknown(): Boolean = drafts.get<Boolean>(DELETION_KEY) == true

    /**
     * Drops the session of this ViewModel without touching the stored token, which belongs to
     * another one by now, and starts from that token.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun startAgain() {
        current = SessionState.Loading
        forgetWhatWasKept()
        start()
    }

    /**
     * Removes what was typed or chosen in a session, so that it never reaches the next one.
     *
     * Throws no exceptions.
     */
    private fun forgetWhatWasKept() {
        drafts.keys().toList().forEach { drafts.remove<Any>(it) }
        paymentModes.forget()
    }

    /**
     * Leaves the signed-in screens for the screen that belongs to a failure.
     *
     * @param failure why the user is no longer in.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun leave(failure: ApiFailure) {
        current = SessionState.Loading
        show(failure)
    }

    /**
     * Shows a new display name everywhere (PROF-1). It does nothing when the user is not in.
     *
     * Throws no exceptions.
     *
     * @param displayName the name that the server has now.
     */
    private fun renamed(displayName: String) {
        if (current is SessionState.LoggedIn) current = SessionState.LoggedIn(displayName)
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
        sessionToken = auth.token()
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
            current = SessionState.LoggedIn(account.displayName)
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
        // The session is gone, so nothing that was typed or chosen in it may reach the next one.
        sessionToken = null
        forgetWhatWasKept()
        val notice = when (val answer = loadNotice()) {
            is ApiResult.Success -> answer.value
            is ApiResult.Failure -> when (answer.failure) {
                // The farewell is kept for the login screen that "Retry" leads to.
                ApiFailure.NoConnection, is ApiFailure.UpdateRequired -> return show(answer.failure)
                else -> null
            }
        }
        current = SessionState.LoggedOut(notice, farewell = farewell)
        farewell = null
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
                current = SessionState.NoticeRequired(answer.value, problem = problem)
            is ApiResult.Failure -> when (answer.failure) {
                // Asking for the notice again would go round in circles.
                ApiFailure.NoticeRequired, ApiFailure.NoticeOutdated ->
                    current = SessionState.Unavailable(answer.failure)
                else -> show(answer.failure)
            }
        }
    }

    /**
     * Shows the screen that belongs to a failure. A session that is over is deleted, with the
     * Google account choice.
     *
     * @param failure why a call did not succeed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun show(failure: ApiFailure) {
        when (failure) {
            ApiFailure.Unauthenticated -> {
                auth.forgetSession()
                credentials.clear()
                if (deletionUnknown()) farewell = Farewell.CHECK_DELETED
                showLogin()
            }
            ApiFailure.NoticeRequired -> showNotice()
            // The new text is loaded first, and the screen says that it changed.
            ApiFailure.NoticeOutdated -> showNotice(failure)
            ApiFailure.NotOpen -> current = SessionState.NotOpen
            ApiFailure.NoConnection -> current = SessionState.NoConnection
            is ApiFailure.UpdateRequired ->
                current = SessionState.UpdateRequired(failure.minimumVersion)
            // The expense failures are for the screen of the expense, not for the session.
            is ApiFailure.RateLimited, is ApiFailure.Other, is ApiFailure.InvalidExpense,
            ApiFailure.ExpenseChanged, ApiFailure.ExpenseIdConflict, ApiFailure.NotFound,
            is ApiFailure.InvalidName,
            ApiFailure.CollectionNameUsed, ApiFailure.CollectionLimit,
            ApiFailure.CollectionIdConflict, is ApiFailure.InvalidCollection,
            -> current = SessionState.Unavailable(failure)
        }
    }

    /**
     * Gets a one-time value, lets the user choose an account, and logs in with it.
     *
     * @param google Google sign-in for the activity that shows the button.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun logIn(google: GoogleSignIn) {
        val screen = current as? SessionState.LoggedOut ?: return
        current = screen.copy(signingIn = true, problem = null)
        val nonce = when (val answer = auth.newNonce()) {
            is ApiResult.Success -> answer.value
            is ApiResult.Failure -> return loginFailed(screen, answer.failure)
        }
        when (val chosen = google.idToken(nonce)) {
            GoogleSignInResult.Cancelled ->
                current = screen.copy(signingIn = false, problem = null)
            GoogleSignInResult.Failed ->
                current = screen.copy(signingIn = false, problem = LoginProblem.Google)
            is GoogleSignInResult.IdToken -> when (val answer = auth.logIn(chosen.idToken)) {
                is ApiResult.Success -> {
                    sessionToken = auth.token()
                    enterAfterLogin(screen.notice)
                }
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
            else -> current =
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
            is ApiResult.Success -> current = SessionState.LoggedIn(account.displayName)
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
        val screen = current as? SessionState.NoticeRequired ?: return
        current = screen.copy(accepting = true, problem = null)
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
                current = screen.copy(accepting = false, problem = failure)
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
                    // One count for both, so that a write in either reloads what shows both.
                    val changes = MutableStateFlow(0)
                    SessionViewModel(
                        HttpAuthRepository(client.create(AuthApi::class.java), tokens),
                        HttpAccountRepository(client.create(AccountApi::class.java)),
                        HttpExpenseRepository(client.create(ExpenseApi::class.java), changes),
                        HttpProfileRepository(client.create(AccountApi::class.java)),
                        HttpCollectionRepository(client.create(CollectionApi::class.java), changes),
                        createSavedStateHandle(),
                        paymentModeStore(app),
                        CredentialManagerState(app),
                    )
                }
            }
        }
    }
}
