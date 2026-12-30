package io.github.rj_4.spendcairn.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * A profile that answers what the test says and records what was asked of it. Like the real one,
 * it passes on the name of every account that it gives.
 */
class FakeProfileRepository : ProfileRepository {
    override val names = MutableSharedFlow<String>(extraBufferCapacity = 8)

    override val sessionFailures: Flow<ApiFailure> get() = failures

    /** Where a test sends a failure that concerns the session. */
    val failures = MutableSharedFlow<ApiFailure>(extraBufferCapacity = 1)

    /** Answers [profile]. It may wait. */
    var onProfile: suspend () -> ApiResult<Account> =
        { ApiResult.Success(Account("Asha", email = "as***@example.com", expenseCount = 3)) }

    /** Answers [rename]. It may wait. */
    var onRename: suspend (String) -> ApiResult<Account> =
        { name -> ApiResult.Success(Account(name, email = "as***@example.com", expenseCount = 3)) }

    /** Answers [notice]. It may wait. */
    var onNotice: suspend () -> ApiResult<Notice> =
        { ApiResult.Success(Notice(1, "Privacy notice", listOf("Made-up text."))) }

    /** The names that were sent. */
    val renames = mutableListOf<String>()

    /** How often the profile was asked for. */
    var asked = 0

    /**
     * Counts the call and gives the answer of [onProfile].
     *
     * @return the answer.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun profile(): ApiResult<Account> {
        asked++
        return named(onProfile())
    }

    /**
     * Records the name and gives the answer of [onRename].
     *
     * @param displayName the new name.
     * @return the answer.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun rename(displayName: String): ApiResult<Account> {
        renames += displayName
        return named(onRename(displayName))
    }

    /**
     * Gives the answer of [onNotice].
     *
     * @return the answer.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun notice(): ApiResult<Notice> = onNotice()

    /**
     * Passes on the name of an account.
     *
     * Throws no exceptions.
     *
     * @param result what came of the call.
     * @return [result].
     */
    private fun named(result: ApiResult<Account>): ApiResult<Account> {
        if (result is ApiResult.Success) names.tryEmit(result.value.displayName)
        return result
    }
}
