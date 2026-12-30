package io.github.rj_4.spendcairn.ui.session

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Notice

/** Where the user is between opening the app and using it. Each value is one screen. */
sealed interface SessionState {
    /** Waiting for an answer. */
    data object Loading : SessionState

    /**
     * The login screen.
     *
     * @property notice the privacy notice that the screen links to, or `null` if it could not be
     *   loaded. The user is then asked to accept it after the login.
     * @property signingIn whether a login is running, so that the button waits.
     * @property problem why the last attempt did not work, or `null`.
     * @property farewell what to say about an account that was just deleted, or `null`.
     */
    data class LoggedOut(
        val notice: Notice?,
        val signingIn: Boolean = false,
        val problem: LoginProblem? = null,
        val farewell: Farewell? = null,
    ) : SessionState

    /** The Google account may not use the app. The screen offers "Use another account". */
    data object NotOpen : SessionState

    /**
     * The privacy notice screen, with an explicit accept button and a button that does not accept
     * and logs out.
     *
     * @property notice the notice to show.
     * @property accepting whether the acceptance is being sent.
     * @property problem why the last attempt did not work, or `null`.
     *   [ApiFailure.NoticeOutdated] means that [notice] is a newer text than the one before.
     */
    data class NoticeRequired(
        val notice: Notice,
        val accepting: Boolean = false,
        val problem: ApiFailure? = null,
    ) : SessionState

    /**
     * The user is in.
     *
     * @property displayName the user's name.
     */
    data class LoggedIn(val displayName: String) : SessionState

    /**
     * This version of the app is too old, and nothing else can be done with it.
     *
     * @property minimumVersion oldest version that works, or `null` if the server did not say.
     */
    data class UpdateRequired(val minimumVersion: String?) : SessionState

    /** The server cannot be reached. The screen offers Retry. */
    data object NoConnection : SessionState

    /**
     * The server answered, but not with what the app needs. The screen offers Retry.
     *
     * @property failure what it answered.
     */
    data class Unavailable(val failure: ApiFailure) : SessionState
}

/** Why a login from the login screen did not work. */
sealed interface LoginProblem {
    /** Google sign-in did not work on this phone. */
    data object Google : LoginProblem

    /**
     * The server refused or could not do it.
     *
     * @property failure what it answered.
     */
    data class Server(val failure: ApiFailure) : LoginProblem
}

/** What the login screen says after a deletion of the account (PROF-3). */
enum class Farewell {
    /** The server confirmed the deletion. */
    DELETED,

    /** The session ended without that confirmation. */
    CHECK_DELETED,
}

/** How far the deletion of the account is (PROF-3). */
enum class Deletion {
    /** Nothing was asked for. */
    IDLE,

    /** It is being sent, and nothing else can be done until the answer. */
    SENDING,

    /** No answer came, so the account may or may not be deleted. */
    NO_ANSWER,

    /** The server failed, so the account may or may not be deleted. */
    FAILED,

    /** The server refused or failed, and the account is still there. */
    NOT_DELETED,

    /** The server refused because of too many requests, so nothing was deleted. */
    TOO_MANY_TRIES,
}
