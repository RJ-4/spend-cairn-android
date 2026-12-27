package io.github.rj_4.spendcairn.data

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * The server's login endpoints.
 */
interface AuthApi {
    /**
     * Asks for a one-time value to put into the Google login.
     *
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @POST("api/v1/auth/nonce")
    suspend fun nonce(): Response<NonceResponse>

    /**
     * Logs in with what Google gave the app.
     *
     * @param login the Google ID token.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @POST("api/v1/auth/google")
    suspend fun google(@Body login: GoogleLoginRequest): Response<SessionResponse>

    /**
     * Ends the session of the token that the request carries.
     *
     * @param authorization `Bearer` and the token. It is passed here because the token is already
     *   deleted from the phone, so the client does not add it.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     */
    @POST("api/v1/auth/logout")
    suspend fun logout(@Header("Authorization") authorization: String): Response<Unit>
}

/**
 * The answer with a one-time value.
 *
 * @property nonce the value.
 */
@Serializable
data class NonceResponse(val nonce: String)

/**
 * The body of a Google login.
 *
 * @property idToken the token that Google signed.
 */
@Serializable
data class GoogleLoginRequest(val idToken: String)

/**
 * The answer to a login.
 *
 * @property token the session token.
 */
@Serializable
data class SessionResponse(val token: String)
