package io.github.rj_4.spendcairn.data

import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Logs in and out, and keeps the session token.
 */
interface AuthRepository {
    /**
     * Says whether a session token is stored. The server decides whether it is still valid.
     *
     * @return `true` if one is stored.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun hasSession(): Boolean

    /**
     * The stored session token, to tell whether the phone still holds that of a session.
     *
     * @return the token, or `null` if none is stored.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun token(): String?

    /**
     * Asks for a one-time value to put into the Google login.
     *
     * @return the value, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun newNonce(): ApiResult<String>

    /**
     * Logs in and stores the session token.
     *
     * @param idToken the Google ID token.
     * @return success once the token is stored, or why the login did not happen.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun logIn(idToken: String): ApiResult<Unit>

    /**
     * Deletes the token on the phone, and then tells the server to end the session. The token is
     * gone before the server is asked, so it is gone even if the server cannot be reached, the
     * caller is cancelled or the app's process ends while waiting.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun logOut()

    /**
     * Deletes the token on the phone without telling the server, for a session that is over.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun forgetSession()
}

/**
 * Logs in and out over HTTP.
 *
 * @property api the login endpoints.
 * @property tokens where the session token is stored.
 * @property disk runs the reading and writing of the token.
 */
class HttpAuthRepository(
    private val api: AuthApi,
    private val tokens: TokenStore,
    private val disk: CoroutineDispatcher = Dispatchers.IO,
) : AuthRepository {
    /**
     * Says whether a session token is stored.
     *
     * @return `true` if one is stored and can be read.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun hasSession(): Boolean = withContext(disk) { tokens.read() != null }

    /**
     * Reads the stored token.
     *
     * @return the token, or `null` if none is stored or it cannot be read.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun token(): String? = withContext(disk) { tokens.read() }

    /**
     * Asks the server for a one-time value.
     *
     * @return the value, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun newNonce(): ApiResult<String> =
        when (val answer = apiCall { api.nonce() }) {
            is ApiResult.Success -> ApiResult.Success(answer.value.nonce)
            is ApiResult.Failure -> answer
        }

    /**
     * Logs in and stores the session token.
     *
     * @param idToken the Google ID token.
     * @return success once the token is stored. A phone that cannot store it gives
     *   [ApiFailure.Other].
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun logIn(idToken: String): ApiResult<Unit> =
        when (val answer = apiCall { api.google(GoogleLoginRequest(idToken)) }) {
            is ApiResult.Success -> withContext(disk) { store(answer.value.token) }
            is ApiResult.Failure -> answer
        }

    /**
     * Deletes the token, and then ends its session on the server, whatever the server says. Without
     * a stored token the server is not asked.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun logOut() {
        val token = withContext(NonCancellable + disk) { tokens.read().also { tokens.clear() } }
        if (token != null) apiCommand { api.logout("Bearer $token") }
    }

    /**
     * Deletes the stored token.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun forgetSession() = withContext(disk) { tokens.clear() }

    /**
     * Stores a new session token.
     *
     * Throws no exceptions.
     *
     * @param token the token.
     * @return success, or [ApiFailure.Other] if the phone cannot encrypt or write it.
     */
    private fun store(token: String): ApiResult<Unit> = try {
        tokens.write(token)
        ApiResult.Success(Unit)
    } catch (_: IOException) {
        ApiResult.Failure(ApiFailure.Other(null))
    } catch (_: GeneralSecurityException) {
        ApiResult.Failure(ApiFailure.Other(null))
    } catch (_: ProviderException) {
        ApiResult.Failure(ApiFailure.Other(null))
    }
}
