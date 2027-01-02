package io.github.rj_4.spendcairn.data

import kotlinx.coroutines.flow.MutableSharedFlow

/** What the fake repository answers until a test says otherwise. */
private val NO_ANSWER = ApiResult.Failure(ApiFailure.NoConnection)

/**
 * Collections that answer what the test says, for the unit tests and the UI tests. A test replaces
 * the answer of the calls it needs, or gives it to [StoredCollections], which answers them all. As
 * with the real repositories, its [changes] are those of the expenses. A test raises them and
 * sends [sessionFailures] itself. A fake tick sets [unannounced], as a real one is not counted
 * before [announceTicks].
 *
 * @param expenses the fake expenses whose changes it shares.
 */
class FakeCollectionRepository(
    expenses: FakeExpenseRepository = FakeExpenseRepository(),
) : CollectionRepository {
    override val changes = expenses.changes
    override val sessionFailures = MutableSharedFlow<ApiFailure>(extraBufferCapacity = 1)

    /** Whether a tick is still to be announced. */
    var unannounced = false

    var onList: suspend (CollectionFilter, ExpenseSort) -> ApiResult<CollectionList> =
        { _, _ -> NO_ANSWER }
    var onGet: suspend (String) -> ApiResult<CollectionDetails> = { NO_ANSWER }
    var onCreate: suspend (String, String) -> ApiResult<CollectionDetails> = { _, _ -> NO_ANSWER }
    var onRename: suspend (String, String) -> ApiResult<CollectionDetails> = { _, _ -> NO_ANSWER }
    var onDelete: suspend (String) -> ApiResult<Unit> = { NO_ANSWER }
    var onAddExpense: suspend (String, String) -> ApiResult<CollectionCount> =
        { _, _ -> NO_ANSWER }
    var onRemoveExpense: suspend (String, String) -> ApiResult<CollectionCount> =
        { _, _ -> NO_ANSWER }

    /** Raises [changes] once if [unannounced], as the real one does. Throws no exceptions. */
    override fun announceTicks() {
        if (unannounced) changes.value++
        unannounced = false
    }

    /**
     * Gives the test's answer to a list.
     *
     * @param filter which collections.
     * @param sort the order.
     * @return what [onList] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun list(filter: CollectionFilter, sort: ExpenseSort) = onList(filter, sort)

    /**
     * Gives the test's answer to a view.
     *
     * @param id ID of the collection.
     * @return what [onGet] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun collection(id: String) = onGet(id)

    /**
     * Gives the test's answer to a create.
     *
     * @param id ID of the new collection.
     * @param name its name.
     * @return what [onCreate] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun create(id: String, name: String) = onCreate(id, name)

    /**
     * Gives the test's answer to a rename.
     *
     * @param id ID of the collection.
     * @param name the new name.
     * @return what [onRename] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun rename(id: String, name: String) = onRename(id, name)

    /**
     * Gives the test's answer to a delete.
     *
     * @param id ID of the collection.
     * @return what [onDelete] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun delete(id: String) = onDelete(id)

    /**
     * Gives the test's answer to putting an expense in.
     *
     * @param id ID of the collection.
     * @param expenseId ID of the expense.
     * @return what [onAddExpense] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun addExpense(id: String, expenseId: String) = onAddExpense(id, expenseId)

    /**
     * Gives the test's answer to taking an expense out.
     *
     * @param id ID of the collection.
     * @param expenseId ID of the expense.
     * @return what [onRemoveExpense] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun removeExpense(id: String, expenseId: String) =
        onRemoveExpense(id, expenseId)
}
