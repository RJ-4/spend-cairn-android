package io.github.rj_4.spendcairn.data

/**
 * The user's account and the privacy notice.
 */
interface AccountRepository {
    /**
     * Asks who is logged in.
     *
     * @return the account, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun me(): ApiResult<Account>

    /**
     * Gets the current privacy notice.
     *
     * @return the notice, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun notice(): ApiResult<Notice>

    /**
     * Accepts a version of the privacy notice and confirms that the user is 18 or older. Call this
     * only when the user did both.
     *
     * @param version version of the notice that the user saw or was linked to.
     * @return success, or why the server did not record it.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun acceptNotice(version: Int): ApiResult<Unit>

    /**
     * Deletes the account with all its data (PROF-3). A failure without an answer, such as
     * [ApiFailure.NoConnection], does not say that nothing was deleted.
     *
     * @param token the session token of the account to delete.
     * @return success, or why the server did not confirm the deletion.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun delete(token: String): ApiResult<Unit>
}

/**
 * Reads and changes the account over HTTP.
 *
 * @property api the account endpoints.
 */
class HttpAccountRepository(private val api: AccountApi) : AccountRepository {
    /**
     * Asks the server who is logged in.
     *
     * @return the account, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun me(): ApiResult<Account> = apiCall { api.me() }

    /**
     * Gets the current privacy notice from the server.
     *
     * @return the notice, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun notice(): ApiResult<Notice> = apiCall { api.notice() }

    /**
     * Sends the acceptance to the server.
     *
     * @param version version of the notice that the user saw or was linked to.
     * @return success, or why the server did not record it.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun acceptNotice(version: Int): ApiResult<Unit> =
        apiCommand { api.acceptNotice(NoticeAcceptance(version, adult = true)) }

    /**
     * Asks the server to delete the account.
     *
     * @param token the session token of the account to delete.
     * @return success, or why the server did not confirm the deletion.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun delete(token: String): ApiResult<Unit> =
        apiCommand { api.delete("Bearer $token") }
}
