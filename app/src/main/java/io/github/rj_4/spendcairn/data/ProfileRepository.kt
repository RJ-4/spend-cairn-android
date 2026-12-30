package io.github.rj_4.spendcairn.data

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext

/**
 * What the Profile screen reads and changes, for a user who is in.
 *
 * A [rename] that has started is finished even if its caller is cancelled, so that [names] learns
 * its outcome.
 */
interface ProfileRepository {
    /**
     * The user's display name, each time the server says what it is, so that every screen shows
     * the newest one (PROF-1).
     */
    val names: Flow<String>

    /**
     * Failures of any call that concern the whole session, not the screen that made the call: the
     * session is over, the privacy notice has to be accepted, or the app is too old.
     */
    val sessionFailures: Flow<ApiFailure>

    /**
     * Gets the profile as the server has it now.
     *
     * @return the account, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun profile(): ApiResult<Account>

    /**
     * Changes the display name (PROF-1). Sending the same name again changes nothing, so it can be
     * sent again after a lost answer.
     *
     * @param displayName the new name.
     * @return the account with the new name, or why the name was not changed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun rename(displayName: String): ApiResult<Account>

    /**
     * Gets the current privacy notice (PROF-2).
     *
     * @return the notice, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun notice(): ApiResult<Notice>
}

/**
 * Reads and changes the profile over HTTP.
 *
 * @property api the account endpoints.
 */
class HttpProfileRepository(private val api: AccountApi) : ProfileRepository {
    // Only the newest name matters, and only the newest failure ends the session.
    private val newestNames =
        MutableSharedFlow<String>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val failures = MutableSharedFlow<ApiFailure>(extraBufferCapacity = 1)

    override val names: Flow<String> = newestNames.asSharedFlow()

    override val sessionFailures: Flow<ApiFailure> = failures.asSharedFlow()

    /**
     * Asks the server for the profile.
     *
     * @return the account, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun profile(): ApiResult<Account> = named(reported(apiCall { api.me() }))

    /**
     * Sends the new name to the server. The call is not cancelled with its caller, because the
     * server may already be doing it.
     *
     * @param displayName the new name.
     * @return the account with the new name, or why the name was not changed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller was cancelled,
     *   once the call has ended.
     */
    override suspend fun rename(displayName: String): ApiResult<Account> {
        val result = withContext(NonCancellable) {
            named(reported(apiCall { api.rename(NameChange(displayName)) }))
        }
        currentCoroutineContext().ensureActive()
        return result
    }

    /**
     * Gets the notice from the server.
     *
     * @return the notice, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun notice(): ApiResult<Notice> = reported(apiCall { api.notice() })

    /**
     * Passes on the name of an account that the server sent.
     *
     * Throws no exceptions.
     *
     * @param result what came of the call.
     * @return [result].
     */
    private fun named(result: ApiResult<Account>): ApiResult<Account> {
        if (result is ApiResult.Success) newestNames.tryEmit(result.value.displayName)
        return result
    }

    /**
     * Passes on a failure that concerns the whole session, not only the call that got it.
     *
     * Throws no exceptions.
     *
     * @param T what the call gives.
     * @param result what came of the call.
     * @return [result].
     */
    private fun <T> reported(result: ApiResult<T>): ApiResult<T> {
        when (val failure = (result as? ApiResult.Failure)?.failure) {
            ApiFailure.Unauthenticated, ApiFailure.NoticeRequired, is ApiFailure.UpdateRequired ->
                failures.tryEmit(failure)
            else -> Unit
        }
        return result
    }
}
