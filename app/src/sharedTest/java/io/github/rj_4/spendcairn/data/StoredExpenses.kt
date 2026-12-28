package io.github.rj_4.spendcairn.data

import java.math.BigDecimal

/**
 * Makes a fake repository store expenses as the server does: adding the same ID with the same
 * values again adds nothing, and with other values it is refused (EXP-10, decision 0013). An
 * answer can be lost after the server did the work.
 *
 * @param repository the fake whose add, view and edit it answers.
 */
class StoredExpenses(repository: FakeExpenseRepository) {
    /** What is stored, by ID. */
    val stored = mutableMapOf<String, Expense>()

    /** Every add that arrived, in order. */
    val added = mutableListOf<NewExpense>()

    /** Every edit that arrived, in order. */
    val edits = mutableListOf<ExpenseEdit>()

    /** How many of the next answers to an add or an edit do not reach the app. */
    var answersToLose = 0

    init {
        repository.onAdd = { new ->
            added += new
            val expense = new.asStored()
            when (val old = stored[new.id]) {
                null -> answer(expense.also { stored[new.id] = it })
                expense.copy(version = old.version) -> answer(old)
                else -> ApiResult.Failure(ApiFailure.ExpenseIdConflict)
            }
        }
        repository.onGet = { id ->
            stored[id]?.let { ApiResult.Success(it) } ?: ApiResult.Failure(ApiFailure.NotFound)
        }
        repository.onEdit = { id, edit ->
            edits += edit
            val old = stored.getValue(id)
            val edited = old.copy(
                date = edit.date ?: old.date,
                description = edit.description ?: old.description,
                notes = edit.notes ?: old.notes,
                paymentMode = edit.paymentMode ?: old.paymentMode,
                billAmount = edit.billAmount?.money() ?: old.billAmount,
                paidAmount = edit.paidAmount?.money() ?: old.paidAmount,
                expectedBackAmount = edit.expectedBackAmount?.money() ?: old.expectedBackAmount,
                repaymentStatus = edit.repaymentStatus ?: old.repaymentStatus,
                category = edit.category ?: old.category,
                version = old.version + 1,
            )
            answer(edited.also { stored[id] = it })
        }
    }

    /**
     * Gives the answer, unless it is one of those that get lost.
     *
     * Throws no exceptions.
     *
     * @param expense what the server stored.
     * @return the expense, or that there is no connection.
     */
    private fun answer(expense: Expense): ApiResult<Expense> = if (answersToLose > 0) {
        answersToLose--
        ApiResult.Failure(ApiFailure.NoConnection)
    } else {
        ApiResult.Success(expense)
    }

    /**
     * The expense as the server would store it.
     *
     * Throws no exceptions.
     *
     * @return the stored form of a new expense. Its own expense and pending back are not used by
     *   the form, so they are left at 0.
     */
    private fun NewExpense.asStored() = Expense(
        id = id,
        date = date,
        description = description,
        notes = notes,
        paymentMode = paymentMode,
        billAmount = billAmount.money(),
        paidAmount = (paidAmount ?: billAmount).money(),
        expectedBackAmount = (expectedBackAmount ?: BigDecimal.ZERO).money(),
        repaymentStatus = repaymentStatus,
        myExpenseAmount = BigDecimal.ZERO,
        pendingBackAmount = BigDecimal.ZERO,
        category = category ?: Category.OTHER,
        version = 0,
    )

    /**
     * The amount with 2 decimals, so that equal amounts compare as equal.
     *
     * @return the amount.
     * @throws ArithmeticException if the amount has a part smaller than a paisa.
     */
    private fun BigDecimal.money(): BigDecimal = setScale(2)
}
