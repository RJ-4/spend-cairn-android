package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** What the fake repository answers until a test says otherwise. */
private val OFFLINE = ApiResult.Failure(ApiFailure.NoConnection)

/**
 * Expenses that answer what the test says, for the unit tests and the UI tests. A test replaces
 * the answer of the calls it needs, and can record there what it was asked, or wait, to hold an
 * answer back. It raises [changes] and sends [sessionFailures] itself.
 */
class FakeExpenseRepository : ExpenseRepository {
    override val changes = MutableStateFlow(0)
    override val sessionFailures = MutableSharedFlow<ApiFailure>(extraBufferCapacity = 1)

    /** The order of every list that was asked for, in turn. */
    val sorts = mutableListOf<ExpenseSort>()

    var onAdd: suspend (NewExpense) -> ApiResult<Expense> = { OFFLINE }
    var onGet: suspend (String) -> ApiResult<Expense> = { OFFLINE }
    var onEdit: suspend (String, ExpenseEdit) -> ApiResult<Expense> = { _, _ -> OFFLINE }
    var onDelete: suspend (String) -> ApiResult<Unit> = { OFFLINE }
    var onList: suspend (ExpenseFilter, ExpensePage?) -> ApiResult<ExpensePage> = { _, _ -> OFFLINE }
    var onSummary: suspend (SummaryFilter) -> ApiResult<Summary> = { OFFLINE }
    var onBreakdown: suspend (ReportPeriod) -> ApiResult<Breakdown> = { OFFLINE }
    var onTrend: suspend (YearMonth?) -> ApiResult<Trend> = { OFFLINE }
    var onComparison: suspend (YearMonth?, YearMonth?) -> ApiResult<Comparison> =
        { _, _ -> OFFLINE }

    /**
     * Gives the test's answer to an add.
     *
     * @param expense the new expense.
     * @return what [onAdd] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun add(expense: NewExpense) = onAdd(expense)

    /**
     * Gives the test's answer to a view.
     *
     * @param id ID of the expense.
     * @return what [onGet] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun expense(id: String) = onGet(id)

    /**
     * Gives the test's answer to an edit.
     *
     * @param id ID of the expense.
     * @param edit the edit.
     * @return what [onEdit] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun edit(id: String, edit: ExpenseEdit) = onEdit(id, edit)

    /**
     * Gives the test's answer to a delete.
     *
     * @param id ID of the expense.
     * @return what [onDelete] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun delete(id: String) = onDelete(id)

    /**
     * Gives the test's answer to a list, and records its order in [sorts].
     *
     * @param filter which expenses.
     * @param after the page before, or `null`.
     * @param sort the order.
     * @return what [onList] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun list(
        filter: ExpenseFilter,
        after: ExpensePage?,
        sort: ExpenseSort,
    ): ApiResult<ExpensePage> {
        sorts += sort
        return onList(filter, after)
    }

    /**
     * Gives the test's answer to a summary.
     *
     * @param filter which period.
     * @return what [onSummary] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun summary(filter: SummaryFilter) = onSummary(filter)

    /**
     * Gives the test's answer to a breakdown.
     *
     * @param period which period.
     * @return what [onBreakdown] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun breakdown(period: ReportPeriod) = onBreakdown(period)

    /**
     * Gives the test's answer to a trend.
     *
     * @param month which month.
     * @return what [onTrend] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun trend(month: YearMonth?) = onTrend(month)

    /**
     * Gives the test's answer to a comparison.
     *
     * @param month which month.
     * @param with what it is compared with.
     * @return what [onComparison] gives.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun comparison(month: YearMonth?, with: YearMonth?) =
        onComparison(month, with)
}

/**
 * A made-up expense of ₹500 for tests. Change it with `copy`.
 *
 * Throws no exceptions.
 *
 * @param id its ID.
 * @return the expense.
 */
fun madeUpExpense(id: String = "3f8e1c2a-0000-4000-8000-000000000001") = Expense(
    id = id,
    date = LocalDate.of(2026, 12, 21),
    description = "Made-up lunch",
    paymentMode = PaymentMode.UPI,
    billAmount = BigDecimal("500.00"),
    paidAmount = BigDecimal("500.00"),
    expectedBackAmount = BigDecimal("0.00"),
    myExpenseAmount = BigDecimal("500.00"),
    pendingBackAmount = BigDecimal("0.00"),
    category = Category.OTHER,
    version = 0,
)
