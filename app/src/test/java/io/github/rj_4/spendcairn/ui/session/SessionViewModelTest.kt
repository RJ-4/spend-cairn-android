package io.github.rj_4.spendcairn.ui.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.rj_4.spendcairn.data.Account
import io.github.rj_4.spendcairn.data.AccountRepository
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.AuthRepository
import io.github.rj_4.spendcairn.data.CredentialState
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakePaymentModeStore
import io.github.rj_4.spendcairn.data.FakeProfileRepository
import io.github.rj_4.spendcairn.data.GoogleSignIn
import io.github.rj_4.spendcairn.data.GoogleSignInResult
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.data.PaymentMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The notice that the fake server has at first. */
private val NOTICE = Notice(2, "Privacy", listOf("Made-up text."))

/** A user who accepted the current notice. */
private val ACCEPTED = Account("Asha", noticeVersion = 2, acceptedNoticeVersion = 2)

/** A user who never accepted a notice. */
private val NEW_USER = Account("Asha", noticeVersion = 2)

/** A user who accepted an older notice. */
private val OUTDATED = Account("Asha", noticeVersion = 2, acceptedNoticeVersion = 1)

/** A login that answers what the test says and records what was done. */
private class FakeAuth : AuthRepository {
    var token = false
    var nonce: ApiResult<String> = ApiResult.Success("made-up-nonce")
    var login: ApiResult<Unit> = ApiResult.Success(Unit)
    val idTokens = mutableListOf<String>()
    var logouts = 0
    var forgotten = 0

    /** The token that is stored while [token] says that one is. */
    var stored = "made-up-token"

    /**
     * Says whether there is a token.
     *
     * Throws no exceptions.
     *
     * @return [token].
     */
    override suspend fun hasSession() = token

    /**
     * Gives the stored token.
     *
     * Throws no exceptions.
     *
     * @return [stored], or `null` without a token.
     */
    override suspend fun token() = stored.takeIf { token }

    /**
     * Gives the nonce that the test set.
     *
     * Throws no exceptions.
     *
     * @return [nonce].
     */
    override suspend fun newNonce() = nonce

    /**
     * Records the ID token and gives the answer that the test set.
     *
     * Throws no exceptions.
     *
     * @param idToken the token.
     * @return [login].
     */
    override suspend fun logIn(idToken: String): ApiResult<Unit> {
        idTokens += idToken
        if (login is ApiResult.Success) token = true
        return login
    }

    /** Records a logout. Throws no exceptions. */
    override suspend fun logOut() {
        logouts++
        token = false
    }

    /** Records that the token was deleted. Throws no exceptions. */
    override suspend fun forgetSession() {
        forgotten++
        token = false
    }
}

/** An account that answers what the test says and records the acceptances. */
private class FakeAccounts : AccountRepository {
    var account: ApiResult<Account> = ApiResult.Success(ACCEPTED)
    var currentNotice: ApiResult<Notice> = ApiResult.Success(NOTICE)
    var acceptance: ApiResult<Unit> = ApiResult.Success(Unit)
    val accepted = mutableListOf<Int>()

    /** While set, an acceptance stays unanswered until the test completes it. */
    var saving: CompletableDeferred<Unit>? = null

    /** What [delete] answers. */
    var deletion: ApiResult<Unit> = ApiResult.Success(Unit)

    /** While set, a deletion stays unanswered until the test completes it. */
    var deleting: CompletableDeferred<Unit>? = null

    /** The tokens that the deletion was sent with. */
    val deletedWith = mutableListOf<String>()

    /**
     * Gives the account that the test set.
     *
     * Throws no exceptions.
     *
     * @return [account].
     */
    override suspend fun me() = account

    /**
     * Records the deletion and gives the answer that the test set.
     *
     * @param token the token that it was sent with.
     * @return [deletion].
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun delete(token: String): ApiResult<Unit> {
        deletedWith += token
        deleting?.await()
        return deletion
    }

    /**
     * Gives the notice that the test set.
     *
     * Throws no exceptions.
     *
     * @return [currentNotice].
     */
    override suspend fun notice() = currentNotice

    /**
     * Records the version. After a success the account has accepted it.
     *
     * @param version the accepted version.
     * @return [acceptance].
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun acceptNotice(version: Int): ApiResult<Unit> {
        accepted += version
        saving?.await()
        val user = account
        if (acceptance is ApiResult.Success && user is ApiResult.Success) {
            account = ApiResult.Success(user.value.copy(acceptedNoticeVersion = version))
        }
        return acceptance
    }
}

/** A Google sign-in that the test answers. It counts how often the user was asked. */
private class FakeGoogle(
    var result: GoogleSignInResult = GoogleSignInResult.IdToken("made-up-id-token"),
) : GoogleSignIn {
    val nonces = mutableListOf<String>()

    /** While set, the choice of accounts stays open until the test completes it. */
    var open: CompletableDeferred<Unit>? = null

    /**
     * Records the nonce and answers.
     *
     * @param nonce the one-time value.
     * @return [result].
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun idToken(nonce: String): GoogleSignInResult {
        nonces += nonce
        open?.await()
        return result
    }
}

/** A ViewModel of a signed-in screen, as far as this test needs one. */
private class Probe : ViewModel() {
    var cleared = false

    /** Records that the ViewModel is gone. Throws no exceptions. */
    override fun onCleared() {
        cleared = true
    }
}

/**
 * Gets the probe of the signed-in screens, and makes one if there is none, as a screen does.
 *
 * Throws no exceptions.
 *
 * @param session holds the signed-in ViewModels.
 * @return the probe.
 */
private fun probeOf(session: SessionViewModel): Probe = ViewModelProvider.create(
    session.signedIn,
    viewModelFactory { initializer { Probe() } },
)[Probe::class]

/** Tests where the user is taken between opening the app and using it. */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest {
    private val auth = FakeAuth()
    private val accounts = FakeAccounts()
    private val google = FakeGoogle()
    private val expenses = FakeExpenseRepository()
    private val profiles = FakeProfileRepository()
    private val collections = FakeCollectionRepository(expenses)
    private val modes = FakePaymentModeStore()
    private var cleared = 0

    /** Runs the ViewModel's coroutines on test time. Throws no exceptions. */
    @Before
    fun setMain() = Dispatchers.setMain(StandardTestDispatcher())

    /** Restores the main dispatcher. Throws no exceptions. */
    @After
    fun resetMain() = Dispatchers.resetMain()

    /**
     * Creates the ViewModel, as opening the app does, and lets it finish.
     *
     * Throws no exceptions.
     *
     * @return the ViewModel.
     */
    private fun TestScope.open(): SessionViewModel {
        val viewModel = SessionViewModel(
            auth, accounts, expenses, profiles, collections, SavedStateHandle(), modes,
            CredentialState { cleared++ },
        )
        advanceUntilIdle()
        return viewModel
    }

    /**
     * Taps "Continue with Google" on the login screen and lets it finish.
     *
     * Throws no exceptions.
     *
     * @param viewModel the ViewModel.
     * @return where the user is then.
     */
    private fun TestScope.tapGoogle(viewModel: SessionViewModel): SessionState {
        viewModel.continueWithGoogle(google)
        advanceUntilIdle()
        return viewModel.state.value
    }

    /**
     * Without a token the login screen shows, with the notice.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun `AUTH-5 without a token the login screen links to the notice`() = runTest {
        val viewModel = SessionViewModel(auth, accounts, expenses, profiles, collections, SavedStateHandle(), modes, CredentialState {})
        assertEquals(SessionState.Loading, viewModel.state.value)

        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
    }

    /**
     * With a token and an accepted notice the user is in.
     *
     * @throws AssertionError if not.
     */
    @Test
    fun `AUTH-6 with a stored token the user is in`() = runTest {
        auth.token = true

        assertEquals(SessionState.LoggedIn("Asha"), open().state.value)
    }

    /**
     * A token that the server refuses is deleted.
     *
     * @throws AssertionError if it is kept.
     */
    @Test
    fun `AUTH-6 an ended session deletes the token and shows login`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Failure(ApiFailure.Unauthenticated)

        val viewModel = open()

        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
        assertEquals(1, auth.forgotten)
        assertEquals(false, auth.token)
    }

    /**
     * Without a connection the token stays, and Retry goes on.
     *
     * @throws AssertionError if the token is lost or Retry does nothing.
     */
    @Test
    fun `APP-3 no connection offers retry and keeps the token`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Failure(ApiFailure.NoConnection)
        val viewModel = open()
        assertEquals(SessionState.NoConnection, viewModel.state.value)
        assertEquals(0, auth.forgotten)

        accounts.account = ApiResult.Success(ACCEPTED)
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
    }

    /**
     * Without a connection the login screen is not shown without a token either.
     *
     * @throws AssertionError if another screen is shown.
     */
    @Test
    fun `APP-3 no connection before login is said too`() = runTest {
        accounts.currentNotice = ApiResult.Failure(ApiFailure.NoConnection)

        assertEquals(SessionState.NoConnection, open().state.value)
    }

    /**
     * An old version of the app shows only the update screen.
     *
     * @throws AssertionError if another screen is shown.
     */
    @Test
    fun `APP-2 an old version is asked to update`() = runTest {
        accounts.currentNotice = ApiResult.Failure(ApiFailure.UpdateRequired("1.2.0"))
        assertEquals(SessionState.UpdateRequired("1.2.0"), open().state.value)

        auth.token = true
        accounts.account = ApiResult.Failure(ApiFailure.UpdateRequired("1.3.0"))
        assertEquals(SessionState.UpdateRequired("1.3.0"), open().state.value)
    }

    /**
     * Without the notice the login screen still works.
     *
     * @throws AssertionError if the user cannot log in.
     */
    @Test
    fun `a notice that cannot be loaded does not stop the login screen`() = runTest {
        accounts.currentNotice = ApiResult.Failure(ApiFailure.Other(null))

        assertEquals(SessionState.LoggedOut(notice = null), open().state.value)
    }

    /**
     * Another answer on start offers Retry.
     *
     * @throws AssertionError if the failure is lost or the token deleted.
     */
    @Test
    fun `another failure on start offers retry and keeps the token`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Failure(ApiFailure.Other("BLOCKED"))

        val state = open().state.value

        assertEquals(SessionState.Unavailable(ApiFailure.Other("BLOCKED")), state)
        assertEquals(true, auth.token)
    }

    /**
     * The login passes the server's nonce to Google and Google's token to the server.
     *
     * @throws AssertionError if a value is lost on the way.
     */
    @Test
    fun `AUTH-1 the login uses the server's nonce and Google's token`() = runTest {
        val viewModel = open()

        assertEquals(SessionState.LoggedIn("Asha"), tapGoogle(viewModel))

        assertEquals(listOf("made-up-nonce"), google.nonces)
        assertEquals(listOf("made-up-id-token"), auth.idTokens)
        assertEquals(emptyList<Int>(), accounts.accepted)
    }

    /**
     * A new user accepts by the tap, the version of the login screen.
     *
     * @throws AssertionError if the acceptance is not sent, or has another version.
     */
    @Test
    fun `AUTH-5 the tap accepts the linked notice for a new user`() = runTest {
        accounts.account = ApiResult.Success(NEW_USER)

        assertEquals(SessionState.LoggedIn("Asha"), tapGoogle(open()))

        assertEquals(listOf(2), accounts.accepted)
    }

    /**
     * A user who accepted an older notice is asked, and the tap does not count.
     *
     * @throws AssertionError if the new notice is accepted without asking.
     */
    @Test
    fun `AUTH-5 the tap does not accept a new version for a known user`() = runTest {
        accounts.account = ApiResult.Success(OUTDATED)

        assertEquals(SessionState.NoticeRequired(NOTICE), tapGoogle(open()))

        assertEquals(emptyList<Int>(), accounts.accepted)
    }

    /**
     * A stored token never accepts by itself, also not for a new user.
     *
     * @throws AssertionError if something is accepted without a tap.
     */
    @Test
    fun `AUTH-5 opening the app never accepts by itself`() = runTest {
        auth.token = true
        for (user in listOf(NEW_USER, OUTDATED)) {
            accounts.account = ApiResult.Success(user)

            assertEquals(SessionState.NoticeRequired(NOTICE), open().state.value)
        }
        assertEquals(emptyList<Int>(), accounts.accepted)
    }

    /**
     * Without the notice on the login screen, the user is asked after the login.
     *
     * @throws AssertionError if a notice that the user never saw a link to is accepted.
     */
    @Test
    fun `AUTH-5 a notice that was not linked is not accepted by the tap`() = runTest {
        accounts.account = ApiResult.Success(NEW_USER)
        accounts.currentNotice = ApiResult.Failure(ApiFailure.Other(null))
        val viewModel = open()
        accounts.currentNotice = ApiResult.Success(NOTICE)

        assertEquals(SessionState.NoticeRequired(NOTICE), tapGoogle(viewModel))

        assertEquals(emptyList<Int>(), accounts.accepted)
    }

    /**
     * A notice that changed between the screen and the tap is shown, not accepted.
     *
     * @throws AssertionError if the user is let in.
     */
    @Test
    fun `AUTH-5 a notice that changed during the login is shown`() = runTest {
        accounts.account = ApiResult.Success(Account("Asha", noticeVersion = 3))
        val viewModel = open()
        val newer = NOTICE.copy(version = 3)
        accounts.currentNotice = ApiResult.Success(newer)
        accounts.acceptance = ApiResult.Failure(ApiFailure.NoticeOutdated)

        assertEquals(
            SessionState.NoticeRequired(newer, problem = ApiFailure.NoticeOutdated),
            tapGoogle(viewModel),
        )
    }

    /**
     * The button of the notice screen accepts the shown version and lets the user in.
     *
     * @throws AssertionError if not.
     */
    @Test
    fun `AUTH-5 the accept button accepts the shown version`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Success(OUTDATED)
        val viewModel = open()

        viewModel.acceptNotice()
        advanceUntilIdle()

        assertEquals(listOf(2), accounts.accepted)
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
    }

    /**
     * A failed acceptance stays on the notice screen with the problem, and works when tried again.
     *
     * @throws AssertionError if the screen or the problem is lost.
     */
    @Test
    fun `AUTH-5 a failed acceptance stays on the notice`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Success(OUTDATED)
        accounts.acceptance = ApiResult.Failure(ApiFailure.RateLimited(5))
        val viewModel = open()

        viewModel.acceptNotice()
        advanceUntilIdle()

        assertEquals(
            SessionState.NoticeRequired(NOTICE, problem = ApiFailure.RateLimited(5)),
            viewModel.state.value,
        )

        accounts.acceptance = ApiResult.Success(Unit)
        viewModel.acceptNotice()
        advanceUntilIdle()
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
    }

    /**
     * The acceptance that goes with the tap fails: the notice screen says so, and only a tap on
     * its button tries again.
     *
     * @throws AssertionError if the problem is lost or something is sent without a tap.
     */
    @Test
    fun `AUTH-5 a failed acceptance after the login can be tried again`() = runTest {
        accounts.account = ApiResult.Success(NEW_USER)
        val failure = ApiFailure.Other("INTERNAL_SERVER_ERROR")
        accounts.acceptance = ApiResult.Failure(failure)
        val viewModel = open()

        assertEquals(SessionState.NoticeRequired(NOTICE, problem = failure), tapGoogle(viewModel))
        assertEquals(listOf(2), accounts.accepted)

        accounts.acceptance = ApiResult.Success(Unit)
        viewModel.acceptNotice()
        advanceUntilIdle()
        assertEquals(listOf(2, 2), accounts.accepted)
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
    }

    /**
     * A user who is in meets a raised version the next time the app is opened.
     *
     * @throws AssertionError if the user is let in without the new notice.
     */
    @Test
    fun `PRIV-2 a raised version is asked for on the next start`() = runTest {
        auth.token = true
        assertEquals(SessionState.LoggedIn("Asha"), open().state.value)

        val newer = NOTICE.copy(version = 3)
        accounts.currentNotice = ApiResult.Success(newer)
        accounts.account = ApiResult.Success(ACCEPTED.copy(noticeVersion = 3))

        assertEquals(SessionState.NoticeRequired(newer), open().state.value)
        assertEquals(emptyList<Int>(), accounts.accepted)
    }

    /**
     * A server that refuses a call until the notice is accepted leads to the notice.
     *
     * @throws AssertionError if another screen is shown.
     */
    @Test
    fun `PRIV-2 a 403 NOTICE_REQUIRED shows the notice`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Failure(ApiFailure.NoticeRequired)

        assertEquals(SessionState.NoticeRequired(NOTICE), open().state.value)
        assertEquals(true, auth.token)
        assertEquals(emptyList<Int>(), accounts.accepted)
    }

    /**
     * A notice without a title or text is never linked to, shown or accepted.
     *
     * @throws AssertionError if an empty notice can be accepted.
     */
    @Test
    fun `AUTH-5 an empty notice is never accepted`() = runTest {
        for (empty in listOf(
            Notice(2, "Privacy", emptyList()),
            Notice(2, "Privacy", listOf("", "  ")),
            Notice(2, " ", listOf("Made-up text.")),
        )) {
            accounts.currentNotice = ApiResult.Success(empty)
            accounts.account = ApiResult.Success(NEW_USER)
            auth.token = false
            val viewModel = open()
            assertEquals(SessionState.LoggedOut(notice = null), viewModel.state.value)

            assertEquals(SessionState.Unavailable(ApiFailure.Other(null)), tapGoogle(viewModel))
            viewModel.acceptNotice()
            advanceUntilIdle()

            assertEquals(emptyList<Int>(), accounts.accepted)
        }
    }

    /**
     * After an outdated version, a newer notice that cannot be loaded leaves nothing to accept.
     *
     * @throws AssertionError if the old notice can still be accepted.
     */
    @Test
    fun `AUTH-5 a newer notice that cannot be loaded cannot be accepted`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Success(OUTDATED)
        val viewModel = open()
        accounts.currentNotice = ApiResult.Failure(ApiFailure.Other(null))
        accounts.acceptance = ApiResult.Failure(ApiFailure.NoticeOutdated)

        viewModel.acceptNotice()
        advanceUntilIdle()
        viewModel.acceptNotice()
        advanceUntilIdle()

        assertEquals(SessionState.Unavailable(ApiFailure.Other(null)), viewModel.state.value)
        assertEquals(listOf(2), accounts.accepted)
    }

    /**
     * Not accepting is logging out.
     *
     * @throws AssertionError if the session is kept or something is accepted.
     */
    @Test
    fun `AUTH-5 not accepting the notice logs out`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Success(OUTDATED)
        val viewModel = open()

        viewModel.logOut()
        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
        assertEquals(1, auth.logouts)
        assertEquals(1, cleared)
        assertEquals(emptyList<Int>(), accounts.accepted)
    }

    /**
     * While the answer is saved, the screen says so and further taps do nothing.
     *
     * @throws AssertionError if it is sent twice or the user is logged out meanwhile.
     */
    @Test
    fun `AUTH-5 taps while the answer is saved do nothing`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Success(OUTDATED)
        val viewModel = open()
        accounts.saving = CompletableDeferred()

        viewModel.acceptNotice()
        advanceUntilIdle()
        assertEquals(SessionState.NoticeRequired(NOTICE, accepting = true), viewModel.state.value)
        viewModel.acceptNotice()
        viewModel.logOut()
        accounts.saving?.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(2), accounts.accepted)
        assertEquals(0, auth.logouts)
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
    }

    /**
     * An outdated version loads the new notice, and an ended session leads to login.
     *
     * @throws AssertionError if the wrong screen follows.
     */
    @Test
    fun `AUTH-5 an acceptance that is refused leads to the right screen`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Success(OUTDATED)
        val viewModel = open()
        val newer = NOTICE.copy(version = 3)
        accounts.currentNotice = ApiResult.Success(newer)
        accounts.acceptance = ApiResult.Failure(ApiFailure.NoticeOutdated)

        viewModel.acceptNotice()
        advanceUntilIdle()
        // The new text is on the screen, and nothing has accepted it yet.
        assertEquals(
            SessionState.NoticeRequired(newer, problem = ApiFailure.NoticeOutdated),
            viewModel.state.value,
        )
        assertEquals(listOf(2), accounts.accepted)

        accounts.acceptance = ApiResult.Failure(ApiFailure.Unauthenticated)
        viewModel.acceptNotice()
        advanceUntilIdle()
        assertEquals(SessionState.LoggedOut(newer), viewModel.state.value)
        assertEquals(1, auth.forgotten)
    }

    /**
     * A notice that the server asks for but cannot give does not loop.
     *
     * @throws AssertionError if the app keeps asking.
     */
    @Test
    fun `a required notice that cannot be loaded offers retry`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Failure(ApiFailure.NoticeRequired)
        accounts.currentNotice = ApiResult.Failure(ApiFailure.NoticeRequired)

        assertEquals(SessionState.Unavailable(ApiFailure.NoticeRequired), open().state.value)
    }

    /**
     * Closing the choice of accounts is not an error.
     *
     * @throws AssertionError if a problem is shown.
     */
    @Test
    fun `AUTH-1 a cancelled sign-in is not an error`() = runTest {
        val viewModel = open()
        google.result = GoogleSignInResult.Cancelled

        assertEquals(SessionState.LoggedOut(NOTICE), tapGoogle(viewModel))

        assertEquals(emptyList<String>(), auth.idTokens)
    }

    /**
     * A sign-in that does not work is said on the login screen.
     *
     * @throws AssertionError if it is not.
     */
    @Test
    fun `AUTH-1 a failed sign-in is said on the login screen`() = runTest {
        val viewModel = open()
        google.result = GoogleSignInResult.Failed

        assertEquals(
            SessionState.LoggedOut(NOTICE, problem = LoginProblem.Google),
            tapGoogle(viewModel),
        )
    }

    /**
     * A refused login stays on the login screen with the server's reason.
     *
     * @throws AssertionError if the reason is lost.
     */
    @Test
    fun `AUTH-1 a refused login stays on the login screen`() = runTest {
        val viewModel = open()
        val failure = ApiFailure.Other("LOGIN_FAILED")
        auth.login = ApiResult.Failure(failure)

        assertEquals(
            SessionState.LoggedOut(NOTICE, problem = LoginProblem.Server(failure)),
            tapGoogle(viewModel),
        )
    }

    /**
     * Without a nonce the choice of accounts does not open.
     *
     * @throws AssertionError if the user is asked anyway.
     */
    @Test
    fun `AUTH-1 without a nonce the user is not asked`() = runTest {
        val viewModel = open()
        auth.nonce = ApiResult.Failure(ApiFailure.NoConnection)

        assertEquals(SessionState.NoConnection, tapGoogle(viewModel))

        assertEquals(emptyList<String>(), google.nonces)
    }

    /**
     * An account that is not on the list sees "not open", and can choose another.
     *
     * @throws AssertionError if the screens are wrong or Google's state is kept.
     */
    @Test
    fun `AUTH-3 not open offers another account`() = runTest {
        val viewModel = open()
        auth.login = ApiResult.Failure(ApiFailure.NotOpen)
        assertEquals(SessionState.NotOpen, tapGoogle(viewModel))

        viewModel.useAnotherAccount()
        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
        assertEquals(1, cleared)
    }

    /**
     * No connection right after the login leads, after Retry, to the explicit notice screen.
     *
     * @throws AssertionError if Retry accepts the notice by itself.
     */
    @Test
    fun `AUTH-5 retry after a login does not accept by itself`() = runTest {
        val viewModel = open()
        accounts.account = ApiResult.Failure(ApiFailure.NoConnection)
        assertEquals(SessionState.NoConnection, tapGoogle(viewModel))

        accounts.account = ApiResult.Success(NEW_USER)
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(SessionState.NoticeRequired(NOTICE), viewModel.state.value)
        assertEquals(emptyList<Int>(), accounts.accepted)
    }

    /**
     * A second tap while the choice of accounts is open does nothing.
     *
     * @throws AssertionError if the user is asked twice.
     */
    @Test
    fun `a second tap during a login does nothing`() = runTest {
        val viewModel = open()
        google.open = CompletableDeferred()
        assertEquals(SessionState.LoggedOut(NOTICE, signingIn = true), tapGoogle(viewModel))

        tapGoogle(viewModel)
        google.open?.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, google.nonces.size)
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
    }

    /**
     * Logout ends the session and forgets Google's state.
     *
     * @throws AssertionError if either is kept.
     */
    @Test
    fun `AUTH-6 logout ends the session and clears Google's state`() = runTest {
        auth.token = true
        val viewModel = open()

        viewModel.logOut()
        advanceUntilIdle()

        assertEquals(1, auth.logouts)
        assertEquals(1, cleared)
        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
    }

    /**
     * Buttons of screens that are not shown do nothing.
     *
     * @throws AssertionError if something is sent.
     */
    @Test
    fun `buttons of another screen do nothing`() = runTest {
        auth.token = true
        val viewModel = open()

        viewModel.acceptNotice()
        advanceUntilIdle()
        tapGoogle(viewModel)

        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
        assertEquals(emptyList<Int>(), accounts.accepted)
        assertNull(google.nonces.firstOrNull())
    }

    /**
     * What a signed-in screen held is gone after logout, so the next account never sees it.
     *
     * @throws AssertionError if a ViewModel survives the logout.
     */
    @Test
    fun `APP-4 logout clears the signed-in ViewModels`() = runTest {
        auth.token = true
        val viewModel = open()
        val first = probeOf(viewModel)
        assertSame(first, probeOf(viewModel))

        viewModel.logOut()

        advanceUntilIdle()
        assertTrue(first.cleared)
        tapGoogle(viewModel)
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
        assertNotSame(first, probeOf(viewModel))
        assertFalse(probeOf(viewModel).cleared)
    }

    /**
     * When the session ends while a signed-in screen is used, the token is deleted, the login
     * screen shows and nothing of the signed-in screens is left.
     *
     * @throws AssertionError if the user stays in or something is kept.
     */
    @Test
    fun `AUTH-6 an ended session on a signed-in screen shows login`() = runTest {
        auth.token = true
        val viewModel = open()
        val held = probeOf(viewModel)

        expenses.sessionFailures.tryEmit(ApiFailure.Unauthenticated)
        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
        assertEquals(1, auth.forgotten)
        assertTrue(held.cleared)
    }

    /**
     * A new notice that a signed-in screen runs into is shown, and accepting it lets the user back
     * in.
     *
     * @throws AssertionError if the notice is not shown or is accepted without the tap.
     */
    @Test
    fun `AUTH-5 a signed-in screen that needs the notice shows it`() = runTest {
        auth.token = true
        val viewModel = open()
        accounts.account = ApiResult.Success(OUTDATED)

        expenses.sessionFailures.tryEmit(ApiFailure.NoticeRequired)
        advanceUntilIdle()

        assertEquals(SessionState.NoticeRequired(NOTICE), viewModel.state.value)
        assertEquals(emptyList<Int>(), accounts.accepted)
        viewModel.acceptNotice()
        advanceUntilIdle()
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
    }

    /**
     * A signed-in screen that is told the app is too old leads to the update screen.
     *
     * @throws AssertionError if the user stays in.
     */
    @Test
    fun `APP-2 a signed-in screen of an old app shows the update screen`() = runTest {
        auth.token = true
        val viewModel = open()

        expenses.sessionFailures.tryEmit(ApiFailure.UpdateRequired("1.2.0"))
        advanceUntilIdle()

        assertEquals(SessionState.UpdateRequired("1.2.0"), viewModel.state.value)
    }

    /**
     * A failure of a call about collections that concerns the session is acted on too.
     *
     * @throws AssertionError if the user stays in.
     */
    @Test
    fun `COL-2 a session that is over in a collection call leaves the signed-in screens`() =
        runTest {
            val viewModel = open()

            collections.sessionFailures.tryEmit(ApiFailure.Unauthenticated)
            advanceUntilIdle()

            assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
        }

    /**
     * A late answer of a screen that the user has left changes nothing.
     *
     * @throws AssertionError if the screen changes or the token is deleted again.
     */
    @Test
    fun `AUTH-6 a session failure after logout is ignored`() = runTest {
        auth.token = true
        val viewModel = open()
        viewModel.logOut()
        advanceUntilIdle()

        expenses.sessionFailures.tryEmit(ApiFailure.UpdateRequired("1.2.0"))
        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
    }

    /**
     * When the app closes for good, the signed-in ViewModels are cleared too.
     *
     * @throws AssertionError if one is left.
     */
    @Test
    fun `APP-4 closing the session clears the signed-in ViewModels`() = runTest {
        auth.token = true
        val activity = ViewModelStore()
        val viewModel = ViewModelProvider.create(
            activity,
            viewModelFactory {
                initializer {
                    SessionViewModel(auth, accounts, expenses, profiles, collections, SavedStateHandle(), modes, CredentialState {})
                }
            },
        )[SessionViewModel::class]
        advanceUntilIdle()
        val held = probeOf(viewModel)

        activity.clear()

        assertTrue(held.cleared)
    }

    /**
     * What a signed-in screen saved for a recreated process is deleted when the session ends, so
     * that another account never sees it.
     *
     * @throws AssertionError if something is left after a logout or a session that is over.
     */
    @Test
    fun `APP-4 an ended session empties the saved drafts`() = runTest {
        val ends = listOf<(SessionViewModel) -> Unit>(
            { it.logOut() },
            { expenses.sessionFailures.tryEmit(ApiFailure.Unauthenticated) },
        )
        ends.forEach { end ->
            auth.token = true
            val viewModel = open()
            viewModel.drafts["made-up"] = "typed text"

            end(viewModel)
            advanceUntilIdle()

            assertEquals(emptySet<String>(), viewModel.drafts.keys())
        }
    }

    /**
     * The next account on the phone starts with UPI, not with the mode of the one before.
     *
     * @throws AssertionError if the mode stays after a logout or a session that is over.
     */
    @Test
    fun `EXP-2 an ended session forgets the last payment mode`() = runTest {
        val ends = listOf<(SessionViewModel) -> Unit>(
            { it.logOut() },
            { expenses.sessionFailures.tryEmit(ApiFailure.Unauthenticated) },
        )
        ends.forEach { end ->
            auth.token = true
            val viewModel = open()
            modes.remember(PaymentMode.CREDIT_CARD)

            end(viewModel)
            advanceUntilIdle()

            assertEquals(PaymentMode.UPI, modes.lastUsed())
        }
    }

    /**
     * Without a connection the session goes on, so what was saved stays for when it is back.
     *
     * @throws AssertionError if the saved text is lost.
     */
    @Test
    fun `APP-3 saved drafts stay while there is no connection`() = runTest {
        auth.token = true
        accounts.account = ApiResult.Failure(ApiFailure.NoConnection)
        val saved = SavedStateHandle(mapOf("made-up" to "typed text"))

        val viewModel = SessionViewModel(auth, accounts, expenses, profiles, collections, saved, modes, CredentialState {})
        advanceUntilIdle()

        assertEquals(SessionState.NoConnection, viewModel.state.value)
        assertEquals("typed text", viewModel.drafts.get<String>("made-up"))
    }

    /**
     * A new display name from the profile shows at once.
     *
     * @throws AssertionError if the old name stays.
     */
    @Test
    fun `PROF-1 a new display name is shown at once`() = runTest {
        auth.token = true
        val viewModel = open()

        profiles.names.tryEmit("Asha Rao")
        advanceUntilIdle()

        assertEquals(SessionState.LoggedIn("Asha Rao"), viewModel.state.value)
    }

    /**
     * A name that arrives after the logout does not let anyone in.
     *
     * @throws AssertionError if the login screen is left.
     */
    @Test
    fun `PROF-1 a late name does nothing after the logout`() = runTest {
        auth.token = true
        val viewModel = open()
        viewModel.logOut()
        advanceUntilIdle()

        profiles.names.tryEmit("Asha Rao")
        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
    }

    /**
     * A session that ended while Profile asked for something leads to the login screen.
     *
     * @throws AssertionError if the user stays in.
     */
    @Test
    fun `AUTH-6 a session that ended on Profile leads to the login screen`() = runTest {
        auth.token = true
        val viewModel = open()

        profiles.failures.tryEmit(ApiFailure.Unauthenticated)
        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
        assertEquals(1, auth.forgotten)
    }

    /**
     * Opens the app for a user who is in, with a payment mode and typed text kept on the phone.
     *
     * Throws no exceptions.
     *
     * @return the ViewModel.
     */
    private fun TestScope.signedIn(): SessionViewModel {
        auth.token = true
        modes.remember(PaymentMode.CASH)
        val viewModel = open()
        viewModel.drafts["made-up"] = "typed text"
        return viewModel
    }

    /**
     * Checks that the user is on the login screen and that nothing of the account is kept.
     *
     * @param viewModel the ViewModel.
     * @param probe a ViewModel of the signed-in screens from before.
     * @param farewell what the login screen must say.
     * @throws AssertionError if something is left.
     */
    private fun assertForgotten(
        viewModel: SessionViewModel,
        probe: Probe,
        farewell: Farewell = Farewell.CHECK_DELETED,
    ) {
        assertEquals(SessionState.LoggedOut(NOTICE, farewell = farewell), viewModel.state.value)
        assertFalse(auth.token)
        assertTrue(probe.cleared)
        assertTrue(viewModel.drafts.keys().isEmpty())
        assertEquals(PaymentMode.UPI, modes.lastUsed())
        assertEquals(1, cleared)
        assertEquals(Deletion.IDLE, viewModel.deletion.value)
    }

    /**
     * After the deletion nothing of the account stays on the phone, and the login screen shows.
     *
     * @throws AssertionError if something is left.
     */
    @Test
    fun `PROF-3 after the deletion nothing of the user is kept`() = runTest {
        val viewModel = signedIn()
        val probe = probeOf(viewModel)

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(listOf("made-up-token"), accounts.deletedWith)
        // The server has ended the session, so it is not asked to.
        assertEquals(0, auth.logouts)
        assertForgotten(viewModel, probe, Farewell.DELETED)
    }

    /**
     * While the deletion is sent the screen is told so, and neither a second tap, a logout nor a
     * dismissal does anything.
     *
     * @throws AssertionError if it is sent twice or forgotten too early.
     */
    @Test
    fun `PROF-3 a deletion is sent only once at a time`() = runTest {
        val viewModel = signedIn()
        accounts.deleting = CompletableDeferred()

        viewModel.deleteAccount()
        advanceUntilIdle()
        viewModel.deleteAccount()
        viewModel.logOut()
        viewModel.dismissDeletion()
        advanceUntilIdle()
        assertEquals(Deletion.SENDING, viewModel.deletion.value)
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
        accounts.deleting?.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("made-up-token"), accounts.deletedWith)
        assertEquals(0, auth.logouts)
        assertEquals(
            SessionState.LoggedOut(NOTICE, farewell = Farewell.DELETED),
            viewModel.state.value,
        )
    }

    /**
     * A deletion that was sent is finished, and the user is forgotten, even when the ViewModel is
     * gone by then, as after the activity was closed.
     *
     * @throws AssertionError if the answer is not acted on.
     */
    @Test
    fun `PROF-3 a sent deletion is finished when the app is closed`() = runTest {
        val viewModel = signedIn()
        accounts.deleting = CompletableDeferred()
        viewModel.deleteAccount()
        advanceUntilIdle()

        viewModel.viewModelScope.cancel()
        accounts.deleting?.complete(Unit)
        advanceUntilIdle()

        assertFalse(auth.token)
        assertEquals(PaymentMode.UPI, modes.lastUsed())
        assertEquals(1, cleared)
    }

    /**
     * A 401 for the deletion, such as for a retry after a lost answer, ends as a success does.
     *
     * @throws AssertionError if something is left or an error is shown.
     */
    @Test
    fun `PROF-3 a 401 for the deletion ends like a success`() = runTest {
        val viewModel = signedIn()
        val probe = probeOf(viewModel)
        accounts.deletion = ApiResult.Failure(ApiFailure.Unauthenticated)

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertForgotten(viewModel, probe)
    }

    /**
     * When the answer is lost or the server fails after it deleted the account, the next question
     * gets a 401, and the app ends as after a success.
     *
     * @throws AssertionError if the user stays in.
     */
    @Test
    fun `PROF-3 a deleted account is noticed right after a lost answer or an error`() = runTest {
        for (failure in listOf(ApiFailure.NoConnection, ApiFailure.Other(null))) {
            cleared = 0
            accounts.account = ApiResult.Success(ACCEPTED)
            accounts.deletion = ApiResult.Failure(failure)
            val viewModel = signedIn()
            val probe = probeOf(viewModel)
            accounts.account = ApiResult.Failure(ApiFailure.Unauthenticated)

            viewModel.deleteAccount()
            advanceUntilIdle()

            assertForgotten(viewModel, probe)
        }
    }

    /**
     * Without an answer the screen says that the account may be deleted, and the user stays in. A
     * retry that gets a 401 then ends cleanly.
     *
     * @throws AssertionError if the outcome is said wrongly or the retry does not end it.
     */
    @Test
    fun `PROF-3 an unknown outcome is said and can be retried`() = runTest {
        val viewModel = signedIn()
        val probe = probeOf(viewModel)
        accounts.account = ApiResult.Failure(ApiFailure.NoConnection)
        accounts.deletion = ApiResult.Failure(ApiFailure.NoConnection)
        viewModel.deleteAccount()
        advanceUntilIdle()
        assertEquals(Deletion.NO_ANSWER, viewModel.deletion.value)
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
        assertTrue(auth.token)

        accounts.account = ApiResult.Success(ACCEPTED)
        accounts.deletion = ApiResult.Failure(ApiFailure.Other(null))
        viewModel.deleteAccount()
        advanceUntilIdle()
        assertEquals(Deletion.FAILED, viewModel.deletion.value)
        assertFalse(probe.cleared)

        accounts.deletion = ApiResult.Failure(ApiFailure.Unauthenticated)
        viewModel.deleteAccount()
        advanceUntilIdle()

        assertForgotten(viewModel, probe)
    }

    /**
     * A 401 that another call gets after an unknown outcome also clears the Google account choice.
     *
     * @throws AssertionError if something of the user is left.
     */
    @Test
    fun `PROF-3 a later 401 after an unknown outcome ends cleanly`() = runTest {
        val viewModel = signedIn()
        val probe = probeOf(viewModel)
        accounts.account = ApiResult.Failure(ApiFailure.NoConnection)
        accounts.deletion = ApiResult.Failure(ApiFailure.NoConnection)
        viewModel.deleteAccount()
        advanceUntilIdle()
        viewModel.dismissDeletion()
        assertEquals(Deletion.IDLE, viewModel.deletion.value)

        profiles.failures.emit(ApiFailure.Unauthenticated)
        advanceUntilIdle()

        assertForgotten(viewModel, probe)
    }

    /**
     * A refusal for too many requests says that nothing was deleted. An old app sees the update
     * screen and keeps its session.
     *
     * @throws AssertionError if the wrong screen or words follow.
     */
    @Test
    fun `PROF-3 a refused deletion deletes nothing on the phone`() = runTest {
        val viewModel = signedIn()
        accounts.deletion = ApiResult.Failure(ApiFailure.RateLimited(30))
        viewModel.deleteAccount()
        advanceUntilIdle()
        assertEquals(Deletion.TOO_MANY_TRIES, viewModel.deletion.value)
        assertTrue(auth.token)

        accounts.deletion = ApiResult.Failure(ApiFailure.UpdateRequired("9.0.0"))
        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(SessionState.UpdateRequired("9.0.0"), viewModel.state.value)
        assertEquals(Deletion.IDLE, viewModel.deletion.value)
        assertTrue(auth.token)
        assertEquals(PaymentMode.CASH, modes.lastUsed())
    }

    /**
     * Without a user who is in, nothing is sent.
     *
     * @throws AssertionError if it is.
     */
    @Test
    fun `PROF-3 nothing is deleted when nobody is in`() = runTest {
        val viewModel = open()

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(emptyList<String>(), accounts.deletedWith)
    }

    /**
     * An error with the server's own code while the account is still there means that nothing was
     * deleted. Without that code, or without an answer to who is logged in, it stays unknown.
     *
     * @throws AssertionError if the wrong thing is said.
     */
    @Test
    fun `PROF-3 it is said that nothing was deleted only when that is known`() = runTest {
        val viewModel = signedIn()
        val cases = listOf(
            Triple(ApiFailure.Other("INTERNAL_SERVER_ERROR"), true, Deletion.NOT_DELETED),
            Triple(ApiFailure.NotFound, true, Deletion.NOT_DELETED),
            Triple(ApiFailure.Other(null), true, Deletion.FAILED),
            Triple(ApiFailure.NoConnection, true, Deletion.NO_ANSWER),
            Triple(ApiFailure.Other("INTERNAL_SERVER_ERROR"), false, Deletion.FAILED),
        )

        for ((failure, stillThere, expected) in cases) {
            accounts.deletion = ApiResult.Failure(failure)
            accounts.account = if (stillThere) {
                ApiResult.Success(ACCEPTED)
            } else {
                ApiResult.Failure(ApiFailure.NoConnection)
            }
            viewModel.deleteAccount()
            advanceUntilIdle()

            assertEquals(expected, viewModel.deletion.value)
        }
    }

    /**
     * After an unknown outcome a refusal for too many requests does not say that nothing was
     * deleted.
     *
     * @throws AssertionError if it does.
     */
    @Test
    fun `PROF-3 too many tries after an unknown outcome stays unknown`() = runTest {
        val viewModel = signedIn()
        accounts.deletion = ApiResult.Failure(ApiFailure.NoConnection)
        viewModel.deleteAccount()
        advanceUntilIdle()
        accounts.deletion = ApiResult.Failure(ApiFailure.RateLimited(30))

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(Deletion.FAILED, viewModel.deletion.value)
    }

    /**
     * After Android ended the process during a deletion, the next start still says that the
     * account may be deleted, and a session that is over by then says that it may be.
     *
     * @throws AssertionError if the unknown outcome is forgotten.
     */
    @Test
    fun `PROF-3 an unknown outcome survives the end of the process`() = runTest {
        val first = signedIn()
        accounts.deleting = CompletableDeferred()
        first.deleteAccount()
        advanceUntilIdle()
        /** The saved state as Android gives it back. */
        fun copy() = SavedStateHandle(first.drafts.keys().associateWith { first.drafts.get<Any>(it) })
        fun restart(drafts: SavedStateHandle) = SessionViewModel(
            auth, accounts, expenses, profiles, collections, drafts, modes, CredentialState {},
        )

        val stillThere = restart(copy())
        advanceUntilIdle()
        assertEquals(Deletion.NO_ANSWER, stillThere.deletion.value)

        accounts.account = ApiResult.Failure(ApiFailure.Unauthenticated)
        val gone = restart(copy())
        advanceUntilIdle()
        assertEquals(
            SessionState.LoggedOut(NOTICE, farewell = Farewell.CHECK_DELETED),
            gone.state.value,
        )
        first.viewModelScope.cancel()
    }

    /**
     * A session that simply ended, and a logout after it, say nothing about a deletion. The
     * farewell of one is gone with the next login.
     *
     * @throws AssertionError if a line stays or appears.
     */
    @Test
    fun `PROF-3 the farewell does not stay for a later logout`() = runTest {
        val viewModel = signedIn()
        viewModel.deleteAccount()
        advanceUntilIdle()
        tapGoogle(viewModel)

        viewModel.logOut()
        advanceUntilIdle()
        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)

        tapGoogle(viewModel)
        profiles.failures.emit(ApiFailure.Unauthenticated)
        advanceUntilIdle()
        assertEquals(SessionState.LoggedOut(NOTICE), viewModel.state.value)
    }

    /**
     * When the phone holds another session's token, nothing is sent and the token stays.
     *
     * @throws AssertionError if the other account is touched.
     */
    @Test
    fun `PROF-3 another session's account is never deleted`() = runTest {
        val viewModel = signedIn()
        auth.stored = "another-made-up-token"

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(emptyList<String>(), accounts.deletedWith)
        assertTrue(auth.token)
        assertEquals(0, auth.forgotten)
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
        assertTrue(viewModel.drafts.keys().isEmpty())
    }

    /**
     * A late answer to a deletion does not remove the token of a newer session.
     *
     * @throws AssertionError if it is removed.
     */
    @Test
    fun `PROF-3 a late answer keeps a newer session's token`() = runTest {
        val viewModel = signedIn()
        accounts.deleting = CompletableDeferred()
        viewModel.deleteAccount()
        advanceUntilIdle()

        auth.stored = "another-made-up-token"
        accounts.deleting?.complete(Unit)
        advanceUntilIdle()

        assertTrue(auth.token)
        assertEquals(0, auth.forgotten)
        assertEquals(SessionState.LoggedIn("Asha"), viewModel.state.value)
    }
}
