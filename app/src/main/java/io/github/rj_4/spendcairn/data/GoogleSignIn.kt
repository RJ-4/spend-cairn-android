package io.github.rj_4.spendcairn.data

/** What came of asking the user to choose a Google account. */
sealed interface GoogleSignInResult {
    /**
     * The user chose an account.
     *
     * @property idToken the token that Google signed, for the server to check.
     */
    data class IdToken(val idToken: String) : GoogleSignInResult

    /** The user closed the choice. This is not an error. */
    data object Cancelled : GoogleSignInResult

    /** Google sign-in did not work on this phone. */
    data object Failed : GoogleSignInResult
}

/**
 * Lets the user log in with a Google account.
 */
fun interface GoogleSignIn {
    /**
     * Asks the user to choose an account.
     *
     * @param nonce one-time value from the server, which Google puts into the ID token.
     * @return the ID token, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun idToken(nonce: String): GoogleSignInResult
}

/**
 * What the phone remembers about the last Google sign-in.
 */
fun interface CredentialState {
    /**
     * Forgets it, so that the next login starts fresh.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun clear()
}
