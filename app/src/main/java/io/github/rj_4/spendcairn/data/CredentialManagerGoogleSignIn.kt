package io.github.rj_4.spendcairn.data

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/**
 * Google sign-in with Android's Credential Manager, as the "Continue with Google" button starts it.
 *
 * @property webClientId the Web client ID of the Google Cloud project, which the server checks
 *   tokens against. Empty in a build without one, where sign-in always fails.
 * @property getCredential shows the choice of accounts and returns what the user chose.
 */
class CredentialManagerGoogleSignIn(
    private val webClientId: String,
    private val getCredential: suspend (GetCredentialRequest) -> Credential,
) : GoogleSignIn {
    /**
     * Creates the sign-in for a screen.
     *
     * Throws no exceptions.
     *
     * @param activity context of the activity, over which the choice of accounts is shown.
     * @param webClientId the Web client ID.
     */
    constructor(activity: Context, webClientId: String) : this(
        webClientId,
        { request -> CredentialManager.create(activity).getCredential(activity, request).credential },
    )

    /**
     * Asks the user to choose an account.
     *
     * @param nonce one-time value from the server.
     * @return the ID token, [GoogleSignInResult.Cancelled] if the user closed the choice, or
     *   [GoogleSignInResult.Failed].
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun idToken(nonce: String): GoogleSignInResult {
        // Google's library refuses an empty client ID with an exception.
        if (webClientId.isEmpty()) return GoogleSignInResult.Failed
        val option = GetSignInWithGoogleOption.Builder(webClientId).setNonce(nonce).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            read(getCredential(request))
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (_: GetCredentialException) {
            GoogleSignInResult.Failed
        } catch (_: GoogleIdTokenParsingException) {
            GoogleSignInResult.Failed
        }
    }

    /**
     * Takes the ID token out of what Credential Manager returned.
     *
     * @param credential what the user chose.
     * @return the ID token, or [GoogleSignInResult.Failed] for another kind of credential.
     * @throws GoogleIdTokenParsingException if it says to be a Google one but cannot be read.
     */
    private fun read(credential: Credential): GoogleSignInResult =
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            GoogleSignInResult.IdToken(GoogleIdTokenCredential.createFrom(credential.data).idToken)
        } else {
            GoogleSignInResult.Failed
        }
}

/**
 * The sign-in state that Android's Credential Manager keeps.
 *
 * @property context any context of the app.
 */
class CredentialManagerState(private val context: Context) : CredentialState {
    /**
     * Clears the state. A failure is ignored, because logging out must not depend on it.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun clear() {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: ClearCredentialException) {
            // The token is already deleted, and the next login shows the choice of accounts again.
        }
    }
}
