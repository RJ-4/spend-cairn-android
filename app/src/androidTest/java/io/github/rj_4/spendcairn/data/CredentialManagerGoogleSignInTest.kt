package io.github.rj_4.spendcairn.data

import android.os.Bundle
import android.util.Base64
import androidx.credentials.Credential
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** A made-up Web client ID. */
private const val CLIENT_ID = "made-up.apps.googleusercontent.com"

/**
 * Tests what is asked of Credential Manager and how its answers are read, with a stand-in for the
 * choice of accounts. A real Google login needs a phone and an account.
 */
class CredentialManagerGoogleSignInTest {
    /**
     * Signs in with a stand-in for the choice of accounts.
     *
     * Throws no exceptions.
     *
     * @param getCredential what the stand-in does.
     * @return the result.
     */
    private fun signIn(
        getCredential: suspend (GetCredentialRequest) -> Credential,
    ): GoogleSignInResult = runBlocking {
        CredentialManagerGoogleSignIn(CLIENT_ID, getCredential).idToken("made-up-nonce")
    }

    /**
     * Makes an ID token of the right shape. It is put together here, so that no file holds a text
     * that looks like a real token.
     *
     * Throws no exceptions.
     *
     * @return three Base64 parts with made-up values.
     */
    private fun madeUpIdToken(): String =
        listOf("""{"alg":"RS256"}""", """{"sub":"1","email":"asha@example.com"}""", "signature")
            .joinToString(".") {
                Base64.encodeToString(it.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            }

    /**
     * Makes the credential that Google returns.
     *
     * Throws no exceptions.
     *
     * @param idToken the ID token in it.
     * @return the credential.
     */
    private fun googleCredential(idToken: String): Credential {
        val google = GoogleIdTokenCredential.Builder()
            .setId("asha@example.com")
            .setIdToken(idToken)
            .build()
        return CustomCredential(GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, google.data)
    }

    /**
     * Checks that the client ID and the nonce are asked for, and that the ID token comes out.
     *
     * @throws AssertionError if a value is lost.
     */
    @Test
    fun auth1_asksWithTheClientIdAndTheNonceAndReturnsTheIdToken() {
        var asked: GetSignInWithGoogleOption? = null
        val idToken = madeUpIdToken()

        val result = signIn { request ->
            asked = request.credentialOptions.single() as GetSignInWithGoogleOption
            googleCredential(idToken)
        }

        assertEquals(GoogleSignInResult.IdToken(idToken), result)
        assertEquals(CLIENT_ID, asked?.serverClientId)
        assertEquals("made-up-nonce", asked?.nonce)
    }

    /**
     * Checks that closing the choice is told apart from a failure.
     *
     * @throws AssertionError if either is read as the other.
     */
    @Test
    fun auth1_aClosedChoiceIsNotAFailure() {
        assertEquals(
            GoogleSignInResult.Cancelled,
            signIn { throw GetCredentialCancellationException() },
        )
        assertEquals(GoogleSignInResult.Failed, signIn { throw NoCredentialException() })
    }

    /**
     * Checks that another kind of credential, or a broken one, is a failure.
     *
     * @throws AssertionError if it gives a token.
     */
    @Test
    fun auth1_anotherCredentialIsAFailure() {
        assertEquals(GoogleSignInResult.Failed, signIn { CustomCredential("other", Bundle()) })
        assertEquals(
            GoogleSignInResult.Failed,
            signIn {
                CustomCredential(GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle())
            },
        )
    }

    /**
     * Checks that a build without a client ID fails without asking.
     *
     * @throws AssertionError if the user is asked, or it crashes.
     */
    @Test
    fun auth1_withoutAClientIdNothingIsAsked() {
        val signIn = CredentialManagerGoogleSignIn("") { throw AssertionError("The user was asked") }

        assertEquals(GoogleSignInResult.Failed, runBlocking { signIn.idToken("made-up-nonce") })
    }
}
