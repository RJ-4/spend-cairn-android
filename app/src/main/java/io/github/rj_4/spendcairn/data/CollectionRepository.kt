package io.github.rj_4.spendcairn.data

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * The user's collections. They are read from the server every time and never stored on the phone
 * (APP-4).
 *
 * A write ([create], [rename], [delete], [addExpense] or [removeExpense]) that has started is
 * finished even if its caller is cancelled, so that [changes] learns its outcome.
 */
interface CollectionRepository {
    /**
     * The same number as [ExpenseRepository.changes], because a collection and the expenses in it
     * show each other. It goes up after every write through either repository, also one whose
     * outcome is unknown, and when the server says that something is gone. A refused write and a
     * [list] do not raise it, so a screen can load on each value. A tick ([addExpense] or
     * [removeExpense]) raises it only at [announceTicks].
     */
    val changes: StateFlow<Int>

    /**
     * Failures of any call that concern the whole session: the session is over, the privacy notice
     * has to be accepted, or the app is too old. A screen does nothing about them.
     */
    val sessionFailures: Flow<ApiFailure>

    /**
     * Lists the collections (COL-5 to COL-9).
     *
     * @param filter which collections.
     * @param sort the order (COL-8).
     * @return the list, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun list(
        filter: CollectionFilter = CollectionFilter(),
        sort: ExpenseSort = ExpenseSort.NEWEST,
    ): ApiResult<CollectionList>

    /**
     * Gets one collection as it is stored now (COL-10). The first time that it is gone, [changes]
     * goes up, so that a list that still shows it loads again.
     *
     * @param id its ID.
     * @return the collection, or why there is none: [ApiFailure.NotFound] when it is gone.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun collection(id: String): ApiResult<CollectionDetails>

    /**
     * Creates a collection (COL-1). After a lost connection, send the same ID and name again: it is
     * created once.
     *
     * @param id a new UUID.
     * @param name its name.
     * @return the collection, or why there is none: [ApiFailure.CollectionNameUsed],
     *   [ApiFailure.CollectionLimit], [ApiFailure.InvalidCollection] or
     *   [ApiFailure.CollectionIdConflict], or a failure that any call can give.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun create(id: String, name: String): ApiResult<CollectionDetails>

    /**
     * Renames a collection (COL-3). The last rename wins.
     *
     * @param id its ID.
     * @param name the new name.
     * @return the collection, or why it was not renamed: [ApiFailure.CollectionNameUsed],
     *   [ApiFailure.InvalidCollection] or [ApiFailure.NotFound], or a failure that any call can
     *   give.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun rename(id: String, name: String): ApiResult<CollectionDetails>

    /**
     * Deletes a collection, not its expenses (COL-3). The screen asks for confirmation first.
     *
     * @param id its ID.
     * @return success, or why it was not deleted.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun delete(id: String): ApiResult<Unit>

    /**
     * Raises [changes] once if a tick since the last call did something, or may have. Call it when
     * the user is done ticking and every tick is answered, so that the other screens load once and
     * not after each tick, which could reach the limit of requests (LIM-1).
     *
     * Throws no exceptions.
     */
    fun announceTicks()

    /**
     * Puts an expense into a collection (COL-11). Nothing changes if it is in it already.
     *
     * @param id ID of the collection.
     * @param expenseId ID of the expense.
     * @return what the collection adds up to, or why nothing changed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun addExpense(id: String, expenseId: String): ApiResult<CollectionCount>

    /**
     * Takes an expense out of a collection (COL-11). Nothing changes if it is not in it.
     *
     * @param id ID of the collection.
     * @param expenseId ID of the expense.
     * @return what the collection adds up to, or why nothing changed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun removeExpense(id: String, expenseId: String): ApiResult<CollectionCount>
}

/**
 * Reads and changes collections over HTTP. It keeps none of them.
 *
 * @property api the collection endpoints.
 * @property changeCount the number behind [changes], which [HttpExpenseRepository] gets too.
 */
class HttpCollectionRepository(
    private val api: CollectionApi,
    private val changeCount: MutableStateFlow<Int> = MutableStateFlow(0),
) : CollectionRepository {
    private val failures = MutableSharedFlow<ApiFailure>(extraBufferCapacity = 1)

    /** The IDs that [collection] already counted as gone, so that a reload does not loop. */
    private val gone = ConcurrentHashMap.newKeySet<String>()

    /** Whether a tick may have changed something that [changes] has not said yet. */
    private val ticked = AtomicBoolean()

    override val changes: StateFlow<Int> = changeCount.asStateFlow()

    override val sessionFailures: Flow<ApiFailure> = failures.asSharedFlow()

    /**
     * Gets the list from the server.
     *
     * @param filter which collections.
     * @param sort the order.
     * @return the list, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun list(
        filter: CollectionFilter,
        sort: ExpenseSort,
    ): ApiResult<CollectionList> = reported(
        apiCall {
            api.list(
                filter.period,
                filter.back.takeIf { it > 0 },
                filter.from,
                filter.to,
                filter.search.ifEmpty { null },
                sort.takeIf { it != ExpenseSort.NEWEST },
            )
        },
    )

    /**
     * Gets one collection from the server.
     *
     * @param id its ID.
     * @return the collection, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun collection(id: String): ApiResult<CollectionDetails> {
        val result = reported(apiCall { api.get(id) })
        // Only once: the screen of this collection loads again on a change.
        if ((result as? ApiResult.Failure)?.failure == ApiFailure.NotFound && gone.add(id)) {
            countChange()
        }
        return result
    }

    /**
     * Sends the new collection to the server.
     *
     * @param id its ID.
     * @param name its name.
     * @return the collection, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun create(id: String, name: String): ApiResult<CollectionDetails> =
        written { apiCall { api.create(NewCollection(id, name)) } }

    /**
     * Sends the new name to the server.
     *
     * @param id its ID.
     * @param name the new name.
     * @return the collection, or why it was not renamed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun rename(id: String, name: String): ApiResult<CollectionDetails> =
        written { apiCall { api.rename(id, CollectionName(name)) } }

    /**
     * Asks the server to delete the collection.
     *
     * @param id its ID.
     * @return success, or why it was not deleted.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun delete(id: String): ApiResult<Unit> =
        written { apiCommand { api.delete(id) } }

    /**
     * Asks the server to put the expense in.
     *
     * @param id ID of the collection.
     * @param expenseId ID of the expense.
     * @return what the collection adds up to, or why nothing changed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun addExpense(id: String, expenseId: String): ApiResult<CollectionCount> =
        written(::noteTick) { apiCall { api.addExpense(id, expenseId) } }

    /**
     * Asks the server to take the expense out.
     *
     * @param id ID of the collection.
     * @param expenseId ID of the expense.
     * @return what the collection adds up to, or why nothing changed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun removeExpense(
        id: String,
        expenseId: String,
    ): ApiResult<CollectionCount> =
        written(::noteTick) { apiCall { api.removeExpense(id, expenseId) } }

    /** Raises [changes] if [ticked] says so. Throws no exceptions. */
    override fun announceTicks() {
        if (ticked.getAndSet(false)) countChange()
    }

    /** Remembers that a tick is to be announced. Throws no exceptions. */
    private fun noteTick() = ticked.set(true)

    /**
     * Makes a call that changes what is stored, and counts the change. The call is not cancelled
     * with its caller: the server may already be doing it. Only a definite refusal is not counted.
     *
     * @param T what the call gives.
     * @param count what counts the change: at once, or for a tick at [announceTicks].
     * @param call the call.
     * @return what came of the call.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller was cancelled,
     *   once the call has ended.
     */
    private suspend fun <T> written(
        count: () -> Unit = ::countChange,
        call: suspend () -> ApiResult<T>,
    ): ApiResult<T> {
        val result = withContext(NonCancellable) {
            reported(call()).also {
                when ((it as? ApiResult.Failure)?.failure) {
                    null, ApiFailure.NoConnection, is ApiFailure.Other,
                    ApiFailure.NotFound, ApiFailure.CollectionIdConflict,
                    -> count()
                    else -> Unit
                }
            }
        }
        currentCoroutineContext().ensureActive()
        return result
    }

    /** Raises [changes] by one. Throws no exceptions. */
    private fun countChange() = changeCount.update { it + 1 }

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

/**
 * Creates a collection with an ID that the caller keeps across tries. The ID can be taken although
 * the caller made it: an earlier try was stored, its answer was lost, and the name was changed
 * since. Then that collection gets the new name (APP-3). [ApiFailure.NotFound] means that the ID is
 * not this user's, so the next try needs another.
 *
 * @param id its ID.
 * @param name its name.
 * @return the collection, or why there is none.
 * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
 */
suspend fun CollectionRepository.createOrRename(
    id: String,
    name: String,
): ApiResult<CollectionDetails> {
    val answer = create(id, name)
    if ((answer as? ApiResult.Failure)?.failure != ApiFailure.CollectionIdConflict) return answer
    return rename(id, name)
}
