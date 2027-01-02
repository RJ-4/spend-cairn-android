package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate

/**
 * Makes a fake repository store expenses as the server does: adding the same ID with the same
 * values again adds nothing, and with other values it is refused (EXP-10, decision 0013). An edit
 * of an older version is refused (EXP-7). An answer can be lost after the server did the work. As
 * the real repository does, it raises the repository's changes after a write. A collection that an
 * add or edit names must be one of [collectionNames], which [StoredCollections] fills.
 *
 * @param repository the fake whose add, view, edit, delete and list it answers.
 */
class StoredExpenses(private val repository: FakeExpenseRepository) {
    /** What is stored, by ID. */
    val stored = mutableMapOf<String, Expense>()

    /** The name of each collection of the user by its ID. */
    var collectionNames: Map<String, String> = emptyMap()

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
            if (unknown(new.collectionIds)) {
                refused()
            } else {
                val expense = new.asStored()
                val old = stored[new.id]
                written(
                    when {
                        old == null -> answer(expense.also { stored[new.id] = it })
                        // Collections that are not sent match any (design section 4).
                        old == expense.copy(
                            version = old.version,
                            collections = if (new.collectionIds == null) old.collections
                            else expense.collections,
                        ) -> answer(old)
                        else -> ApiResult.Failure(ApiFailure.ExpenseIdConflict)
                    },
                )
            }
        }
        repository.onGet = { id ->
            stored[id]?.let { ApiResult.Success(it) } ?: ApiResult.Failure(ApiFailure.NotFound)
        }
        repository.onEdit = { id, edit ->
            edits += edit
            val old = stored[id]
            if (old != null && old.version == edit.version && unknown(edit.collectionIds)) {
                refused()
            } else {
                written(
                    when {
                        old == null -> ApiResult.Failure(ApiFailure.NotFound)
                        old.version != edit.version -> ApiResult.Failure(ApiFailure.ExpenseChanged)
                        else -> answer(old.edited(edit).also { stored[id] = it })
                    },
                )
            }
        }
        repository.onDelete = { id ->
            deletes += id
            written(
                if (stored.remove(id) == null) ApiResult.Failure(ApiFailure.NotFound)
                else answer(Unit),
            )
        }
        repository.onList = { filter, _ ->
            val collection = filter.collection
            if (collection != null && collection !in collectionNames) {
                ApiResult.Failure(ApiFailure.NotFound)
            } else {
                ApiResult.Success(page(collection))
            }
        }
    }

    /**
     * Says whether an add or edit names a collection that the user does not have.
     *
     * Throws no exceptions.
     *
     * @param ids the collections that it names, or `null`.
     * @return whether one is unknown.
     */
    private fun unknown(ids: List<String>?): Boolean = ids.orEmpty().any { it !in collectionNames }

    /**
     * The refusal of an unknown collection.
     *
     * Throws no exceptions.
     *
     * @return the refusal.
     */
    private fun refused() = ApiResult.Failure(
        ApiFailure.InvalidExpense(mapOf("collectionIds" to "Choose your own collections.")),
    )

    /**
     * The collections as an expense names them, by name.
     *
     * @param ids IDs of collections in [collectionNames].
     * @return them.
     * @throws NoSuchElementException if one is unknown.
     */
    private fun refs(ids: List<String>): List<CollectionRef> =
        ids.distinct().map { CollectionRef(it, collectionNames.getValue(it)) }.sortedBy { it.name }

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
     * The stored expenses on one page, with their totals.
     *
     * Throws no exceptions.
     *
     * @param collection only the expenses of this collection, or `null` for all.
     * @return the page.
     */
    private fun page(collection: String?): ExpensePage {
        val matching = stored.values.filter { expense ->
            collection == null || expense.collections.any { it.id == collection }
        }
        return ExpensePage(
            from = LocalDate.of(2026, 12, 1),
            to = LocalDate.of(2026, 12, 31),
            totals = ExpenseTotals(
                myExpenseAmount = matching.sumOf { it.myExpenseAmount },
                totalPaidAmount = matching.sumOf { it.paidAmount },
                pendingBackAmount = matching.sumOf { it.pendingBackAmount },
            ),
            expenses = matching.sortedByDescending { it.date },
        )
    }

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
            collections = edit.collectionIds?.let { refs(it) } ?: collections,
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
        collections = refs(collectionIds.orEmpty()),
    ).let { it.copy(myExpenseAmount = mine(it), pendingBackAmount = pending(it)) }

    /**
     * The amount with 2 decimals, so that equal amounts compare as equal.
     *
     * @return the amount.
     * @throws ArithmeticException if the amount has a part smaller than a paisa.
     */
    private fun BigDecimal.money(): BigDecimal = setScale(2)
}
