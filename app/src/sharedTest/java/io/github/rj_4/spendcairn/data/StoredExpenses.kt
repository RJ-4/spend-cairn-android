package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate

/**
 * Makes a fake repository store expenses as the server does: adding the same ID with the same
 * values again adds nothing, and with other values it is refused (EXP-10, decision 0013). An edit
 * of an older version is refused (EXP-7). An answer can be lost after the server did the work. As
 * the real repository does, it raises the repository's changes after a write.
 *
 * @param repository the fake whose add, view, edit, delete and list it answers.
 */
class StoredExpenses(private val repository: FakeExpenseRepository) {
    /** What is stored, by ID. */
    val stored = mutableMapOf<String, Expense>()

    /** Every add that arrived, in order. */
    val added = mutableListOf<NewExpense>()

    /** Every edit that arrived, in order. */
    val edits = mutableListOf<ExpenseEdit>()

    /** The ID of every delete that arrived, in order. */
    val deletes = mutableListOf<String>()

    /** How many of the next answers to an add, an edit or a delete do not reach the app. */
    var answersToLose = 0

    init {
        repository.onAdd = { new ->
            added += new
            val expense = new.asStored()
            written(
                when (val old = stored[new.id]) {
                    null -> answer(expense.also { stored[new.id] = it })
                    expense.copy(version = old.version) -> answer(old)
                    else -> ApiResult.Failure(ApiFailure.ExpenseIdConflict)
                },
            )
        }
        repository.onGet = { id ->
            stored[id]?.let { ApiResult.Success(it) } ?: ApiResult.Failure(ApiFailure.NotFound)
        }
        repository.onEdit = { id, edit ->
            edits += edit
            val old = stored[id]
            written(
                when {
                    old == null -> ApiResult.Failure(ApiFailure.NotFound)
                    old.version != edit.version -> ApiResult.Failure(ApiFailure.ExpenseChanged)
                    else -> answer(old.edited(edit).also { stored[id] = it })
                },
            )
        }
        repository.onDelete = { id ->
            deletes += id
            written(
                if (stored.remove(id) == null) ApiResult.Failure(ApiFailure.NotFound)
                else answer(Unit),
            )
        }
        repository.onList = { _, _ -> ApiResult.Success(page()) }
    }

    /**
     * Stores an expense of ₹500 or the given one, as if it had been added earlier.
     *
     * Throws no exceptions.
     *
     * @param expense the expense.
     * @return it.
     */
    fun put(expense: Expense = madeUpExpense()): Expense =
        expense.copy(
            myExpenseAmount = mine(expense),
            pendingBackAmount = pending(expense),
        ).also { stored[it.id] = it }

    /**
     * Changes an expense behind the app's back, as another phone would.
     *
     * @param id its ID.
     * @param change what is changed.
     * @throws NoSuchElementException if it is not stored.
     */
    fun changeElsewhere(id: String, change: Expense.() -> Expense) {
        val old = stored.getValue(id)
        put(old.change().copy(version = old.version + 1))
    }

    /**
     * Every stored expense on one page, with their totals.
     *
     * Throws no exceptions.
     *
     * @return the page.
     */
    private fun page() = ExpensePage(
        from = LocalDate.of(2026, 12, 1),
        to = LocalDate.of(2026, 12, 31),
        totals = ExpenseTotals(
            myExpenseAmount = stored.values.sumOf { it.myExpenseAmount },
            totalPaidAmount = stored.values.sumOf { it.paidAmount },
            pendingBackAmount = stored.values.sumOf { it.pendingBackAmount },
        ),
        expenses = stored.values.sortedByDescending { it.date },
    )

    /**
     * Counts a write, so that the app's list loads again.
     *
     * Throws no exceptions.
     *
     * @param T what the write gives.
     * @param result what came of it.
     * @return [result].
     */
    private fun <T> written(result: ApiResult<T>): ApiResult<T> {
        repository.changes.value++
        return result
    }

    /**
     * Gives the answer, unless it is one of those that get lost.
     *
     * Throws no exceptions.
     *
     * @param T what the call gives.
     * @param value what the server answers.
     * @return the answer, or that there is no connection.
     */
    private fun <T> answer(value: T): ApiResult<T> = if (answersToLose > 0) {
        answersToLose--
        ApiResult.Failure(ApiFailure.NoConnection)
    } else {
        ApiResult.Success(value)
    }

    /**
     * The expense after an edit, with the next version (design section 4).
     *
     * @param edit the changed fields.
     * @return the edited expense.
     * @throws ArithmeticException if an amount has a part smaller than a paisa.
     */
    private fun Expense.edited(edit: ExpenseEdit): Expense {
        val back = edit.expectedBackAmount?.money() ?: expectedBackAmount
        val edited = copy(
            date = edit.date ?: date,
            description = edit.description ?: description,
            notes = if (edit.notes == null) notes else edit.notes.ifEmpty { null },
            paymentMode = edit.paymentMode ?: paymentMode,
            billAmount = edit.billAmount?.money() ?: billAmount,
            paidAmount = edit.paidAmount?.money() ?: paidAmount,
            expectedBackAmount = back,
            // Only with something expected back, and then pending unless it has one (MON-4).
            repaymentStatus = (edit.repaymentStatus ?: repaymentStatus ?: RepaymentStatus.PENDING)
                .takeIf { back.signum() > 0 },
            category = edit.category ?: category,
            version = version + 1,
        )
        return edited.copy(myExpenseAmount = mine(edited), pendingBackAmount = pending(edited))
    }

    /**
     * What the user really spends, as the database calculates it (MON-5).
     *
     * Throws no exceptions.
     *
     * @param expense the expense.
     * @return the amount.
     */
    private fun mine(expense: Expense): BigDecimal =
        if (expense.repaymentStatus == RepaymentStatus.NOT_COMING_BACK) expense.paidAmount
        else expense.paidAmount - expense.expectedBackAmount

    /**
     * What is still to come back, as the database calculates it (MON-6).
     *
     * Throws no exceptions.
     *
     * @param expense the expense.
     * @return the amount.
     */
    private fun pending(expense: Expense): BigDecimal =
        if (expense.repaymentStatus == RepaymentStatus.PENDING) expense.expectedBackAmount
        else BigDecimal("0.00")

    /**
     * The expense as the server would store it.
     *
     * Throws no exceptions.
     *
     * @return the stored form of a new expense.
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
    ).let { it.copy(myExpenseAmount = mine(it), pendingBackAmount = pending(it)) }

    /**
     * The amount with 2 decimals, so that equal amounts compare as equal.
     *
     * @return the amount.
     * @throws ArithmeticException if the amount has a part smaller than a paisa.
     */
    private fun BigDecimal.money(): BigDecimal = setScale(2)
}
