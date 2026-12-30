package io.github.rj_4.spendcairn.data

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST

/**
 * The server's endpoints for the user's account and the privacy notice.
 */
interface AccountApi {
    /**
     * Asks who is logged in.
     *
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/me")
    suspend fun me(): Response<Account>

    /**
     * Changes the display name (PROF-1).
     *
     * @param change the new name.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @PATCH("api/v1/me")
    suspend fun rename(@Body change: NameChange): Response<Account>

    /**
     * Deletes the account with all its data and ends its sessions (PROF-3). It needs no accepted
     * notice.
     *
     * @param authorization `Bearer` and the token of the session whose account goes. It is passed
     *   here so that a newer token on the phone is never used instead.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     */
    @DELETE("api/v1/me")
    suspend fun delete(@Header("Authorization") authorization: String): Response<Unit>

    /**
     * Gets the current privacy notice. No login is needed.
     *
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/notice")
    suspend fun notice(): Response<Notice>

    /**
     * Accepts the privacy notice.
     *
     * @param acceptance what is accepted.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     */
    @POST("api/v1/me/notice-acceptance")
    suspend fun acceptNotice(@Body acceptance: NoticeAcceptance): Response<Unit>
}

/**
 * The logged-in user.
 *
 * @property displayName name to show.
 * @property noticeVersion version of the current privacy notice, or `null` if the server has none.
 * @property acceptedNoticeVersion version that the user accepted, or `null` if none yet.
 * @property email the user's email address with part of it hidden by the server, or `null` if the
 *   server does not say.
 * @property expenseCount how many expenses the user has, or `null` if the server does not say.
 */
@Serializable
data class Account(
    val displayName: String,
    val noticeVersion: Int? = null,
    val acceptedNoticeVersion: Int? = null,
    val email: String? = null,
    val expenseCount: Int? = null,
)

/**
 * The body of a change of the display name.
 *
 * @property displayName the new name.
 */
@Serializable
data class NameChange(val displayName: String)

/**
 * The privacy notice.
 *
 * @property version number that goes up when the notice changes.
 * @property title heading of the notice.
 * @property paragraphs the text.
 */
@Serializable
data class Notice(val version: Int, val title: String, val paragraphs: List<String>)

/**
 * The body of an acceptance. Both values are required, so that neither is ever left to a default.
 *
 * @property version version of the notice that the user saw or was linked to.
 * @property adult whether the user confirmed to be 18 or older.
 */
@Serializable
data class NoticeAcceptance(val version: Int, val adult: Boolean)
