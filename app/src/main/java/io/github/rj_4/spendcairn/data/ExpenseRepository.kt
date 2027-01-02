package io.github.rj_4.spendcairn.data

import java.time.YearMonth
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
 * The user's expenses. They are read from the server every time and never stored on the phone
 * (APP-4).
 *
 * A write ([add], [edit] or [delete]) that has started is finished even if its caller is
 * cancelled, such as when the user leaves the form, so that [changes] learns its outcome.
 */
interface ExpenseRepository {
    /**
     * A number that goes up whenever the stored expenses may differ from what the app shows:
     * after an add, edit or delete, also one whose outcome is unknown, such as after a lost
     * connection, and when the server says that an expense was changed or deleted elsewhere. A
     * refused write does not raise it, and neither do [list], [summary], [breakdown], [trend] and [comparison], so a
     * screen that lists expenses or shows totals can load them when it collects the first number
     * and again after each new one (EXP-9).
     */
    val changes: StateFlow<Int>

    /**
     * Failures of any call that concern the whole session, not the screen that made the call: the
     * session is over, the privacy notice has to be accepted, or the app is too old. The session
     * then leaves the signed-in screens, so a screen does nothing about them.
     */
    val sessionFailures: Flow<ApiFailure>

    /**
     * Adds an expense. After a lost connection, send the same one again: it is added once (EXP-10).
     *
     * @param expense the new expense.
     * @return the stored expense, or why it was not stored.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     * @throws IllegalArgumentException if an amount is below 0.
     * @throws ArithmeticException if an amount has a part smaller than a paisa.
     */
    suspend fun add(expense: NewExpense): ApiResult<Expense>

    /**
     * Gets one expense as it is stored now.
     *
     * @param id ID of the expense.
     * @return the expense, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun expense(id: String): ApiResult<Expense>

    /**
     * Edits an expense.
     *
     * @param id ID of the expense.
     * @param edit the version and the changed fields.
     * @return the expense after the edit, or why nothing changed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     * @throws IllegalArgumentException if an amount is below 0.
     * @throws ArithmeticException if an amount has a part smaller than a paisa.
     */
    suspend fun edit(id: String, edit: ExpenseEdit): ApiResult<Expense>

    /**
     * Deletes an expense for good (EXP-8). The screen asks for confirmation first.
     *
     * @param id ID of the expense.
     * @return success, or why it was not deleted.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun delete(id: String): ApiResult<Unit>

    /**
     * Gets a page of the list, with the totals of all matching expenses.
     *
     * @param filter which expenses.
     * @param after the page before, for the next one, or `null` for the first page. The next page
     *   is asked for with the days of the page before, so that the period does not move at
     *   midnight.
     * @param sort the order. A next page has to be asked for in the order of the page before.
     * @return the page, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     * @throws IllegalArgumentException if [after] is the last page.
     */
    suspend fun list(
        filter: ExpenseFilter,
        after: ExpensePage? = null,
        sort: ExpenseSort = ExpenseSort.NEWEST,
    ): ApiResult<ExpensePage>

    /**
     * Gets the totals of a period and of its categories, for the home screen.
     *
     * @param filter which period.
     * @return the summary, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun summary(filter: SummaryFilter): ApiResult<Summary>

    /**
     * Gets the breakdown of a period by category, for the Analysis screen (ANA-1).
     *
     * @param period which period.
     * @return the breakdown, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun breakdown(period: ReportPeriod): ApiResult<Breakdown>

    /**
     * Gets the days of a month and the months of its year, for the Analysis screen (ANA-2).
     *
     * @param month the month, or `null` for the current one.
     * @return the trend, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun trend(month: YearMonth?): ApiResult<Trend>

    /**
     * Gets a month compared with another one, for the Analysis screen (ANA-3).
     *
     * @param month the month, or `null` for the current one.
     * @param with the month to compare with, or `null` for the month before [month].
     * @return the comparison, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    suspend fun comparison(month: YearMonth?, with: YearMonth?): ApiResult<Comparison>
}

/**
 * Reads and changes expenses over HTTP. It keeps none of them.
 *
 * @property api the expense endpoints.
 * @property changeCount the number behind [changes], which [HttpCollectionRepository] gets too.
 */
class HttpExpenseRepository(
    private val api: ExpenseApi,
    private val changeCount: MutableStateFlow<Int> = MutableStateFlow(0),
) : ExpenseRepository {
    private val failures = MutableSharedFlow<ApiFailure>(extraBufferCapacity = 1)

    override val changes: StateFlow<Int> = changeCount.asStateFlow()

    override val sessionFailures: Flow<ApiFailure> = failures.asSharedFlow()

    /**
     * Sends the new expense to the server.
     *
     * @param expense the new expense.
     * @return the stored expense, or why it was not stored.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     * @throws IllegalArgumentException if an amount is below 0.
     * @throws ArithmeticException if an amount has a part smaller than a paisa.
     */
    override suspend fun add(expense: NewExpense): ApiResult<Expense> =
        written { apiCall { api.add(expense) } }

    /**
     * Gets one expense from the server.
     *
     * @param id ID of the expense.
     * @return the expense, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun expense(id: String): ApiResult<Expense> {
        val result = reported(apiCall { api.get(id) })
        // It was deleted elsewhere, so a list that the app shows is out of date.
        if ((result as? ApiResult.Failure)?.failure == ApiFailure.NotFound) countChange()
        return result
    }

    /**
     * Sends the edit to the server.
     *
     * @param id ID of the expense.
     * @param edit the version and the changed fields.
     * @return the expense after the edit, or why nothing changed.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     * @throws IllegalArgumentException if an amount is below 0.
     * @throws ArithmeticException if an amount has a part smaller than a paisa.
     */
    override suspend fun edit(id: String, edit: ExpenseEdit): ApiResult<Expense> =
        written { apiCall { api.edit(id, edit) } }

    /**
     * Asks the server to delete the expense.
     *
     * @param id ID of the expense.
     * @return success, or why it was not deleted.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun delete(id: String): ApiResult<Unit> =
        written { apiCommand { api.delete(id) } }

    /**
     * Gets a page of the list from the server.
     *
     * @param filter which expenses.
     * @param after the page before, or `null` for the first page.
     * @param sort the order.
     * @return the page, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     * @throws IllegalArgumentException if [after] is the last page.
     */
    override suspend fun list(
        filter: ExpenseFilter,
        after: ExpensePage?,
        sort: ExpenseSort,
    ): ApiResult<ExpensePage> {
        val cursor = after?.let { requireNotNull(it.nextCursor) { "There is no next page" } }
        val period = if (after == null) filter.period else ListPeriod.CUSTOM
        val from = if (after == null) filter.from else after.from
        val to = if (after == null) filter.to else after.to
        val search = filter.search.ifEmpty { null }
        val categories = filter.categories.toList()
        // Left out, it means newest first, which is what an app without the choice asks for.
        val order = sort.takeIf { it != ExpenseSort.NEWEST }
        // The further pages name the days, which a count back from today could move.
        val back = filter.back.takeIf { after == null && it > 0 }
        return reported(
            apiCall { api.list(period, from, to, categories, search, cursor, order, back, filter.collection) },
        )
    }

    /**
     * Gets the summary of a period from the server.
     *
     * @param filter which period.
     * @return the summary, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun summary(filter: SummaryFilter): ApiResult<Summary> = reported(
        apiCall {
            // Left out, it means the current one, and a custom period must not have it.
            api.summary(filter.period, filter.back.takeIf { it > 0 }, filter.from, filter.to)
        },
    )

    /**
     * Gets the breakdown of a period from the server.
     *
     * @param period which period.
     * @return the breakdown, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun breakdown(period: ReportPeriod): ApiResult<Breakdown> =
        reported(apiCall { api.breakdown(period.period, period.from, period.to) })

    /**
     * Gets the trend of a month from the server.
     *
     * @param month the month, or `null` for the current one.
     * @return the trend, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun trend(month: YearMonth?): ApiResult<Trend> =
        reported(apiCall { api.trend(month) })

    /**
     * Gets a comparison from the server.
     *
     * @param month the month, or `null` for the current one.
     * @param with the month to compare with, or `null` for the month before [month].
     * @return the comparison, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun comparison(
        month: YearMonth?,
        with: YearMonth?,
    ): ApiResult<Comparison> = reported(apiCall { api.comparison(month, with) })

    /**
     * Makes a call that changes the stored expenses, and counts the change. The call is not
     * cancelled with its caller: the server may already be doing it, so the count waits for the
     * answer, or for the time limit of the call.
     *
     * @param T what the call gives.
     * @param call the call.
     * @return what came of the call.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller was cancelled,
     *   once the call has ended.
     * @throws IllegalArgumentException if an amount is below 0.
     * @throws ArithmeticException if an amount has a part smaller than a paisa.
     */
    private suspend fun <T> written(call: suspend () -> ApiResult<T>): ApiResult<T> {
        val result = withContext(NonCancellable) {
            reported(call()).also { if (mayHaveChanged(it)) countChange() }
        }
        currentCoroutineContext().ensureActive()
        return result
    }

    /**
     * Says whether the stored expenses may differ after a write. Only a definite refusal means
     * that they do not. After a lost connection or an answer that could not be read, such as a
     * server error, the server may have done it.
     *
     * Throws no exceptions.
     *
     * @param result what came of the write.
     * @return `false` only for a definite refusal that says nothing new about the expenses.
     */
    private fun mayHaveChanged(result: ApiResult<*>): Boolean =
        when ((result as? ApiResult.Failure)?.failure) {
            null, ApiFailure.NoConnection, is ApiFailure.Other -> true
            ApiFailure.ExpenseChanged, ApiFailure.ExpenseIdConflict, ApiFailure.NotFound -> true
            else -> false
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
