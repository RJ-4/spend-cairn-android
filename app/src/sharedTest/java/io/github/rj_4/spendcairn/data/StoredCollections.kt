package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate

/** The year that the fake server takes for the current one. */
private const val THIS_YEAR = 2026

/**
 * Makes a fake repository store collections as the server does, next to the expenses of
 * [StoredExpenses]. Which collections an expense is in is kept in the stored expense, so ticking,
 * the form and the lists agree. It is simpler than the server: its current year is 2026, and it
 * does not check the rules of a name's characters or the limit of 200.
 *
 * @param repository the fake whose calls it answers. Give it the same fake expenses as
 *   [expenses], so that a write raises their changes.
 * @param expenses the stored expenses.
 */
class StoredCollections(
    private val repository: FakeCollectionRepository,
    private val expenses: StoredExpenses,
) {
    /** The name of each stored collection by its ID, the one created first first. */
    val names = linkedMapOf<String, String>()

    /** The filter of every list that was asked for, in turn. */
    val filters = mutableListOf<CollectionFilter>()

    /** The order of every list that was asked for, in turn. */
    val sorts = mutableListOf<ExpenseSort>()

    /** How many of the next answers to a write do not reach the app. */
    var answersToLose = 0

    init {
        expenses.collectionNames = names
        repository.onList = { filter, sort ->
            filters += filter
            sorts += sort
            ApiResult.Success(list(filter, sort))
        }
        repository.onGet = { id -> found(id) { details(id) } }
        repository.onCreate = { id, name -> written(create(id, name.trim())) }
        repository.onRename = { id, name -> written(rename(id, name.trim())) }
        repository.onDelete = { id ->
            written(
                found(id) {
                    members(id).forEach { setMember(it, id, member = false) }
                    names.remove(id)
                    Unit
                },
            )
        }
        val noted = { repository.unannounced = true }
        repository.onAddExpense = { id, expenseId -> written(tick(id, expenseId, true), noted) }
        repository.onRemoveExpense = { id, expenseId -> written(tick(id, expenseId, false), noted) }
    }

    /**
     * Stores a collection, as if it had been created earlier.
     *
     * Throws no exceptions.
     *
     * @param name its name.
     * @param id its ID.
     * @param expenseIds stored expenses that are in it.
     * @return it.
     * @throws NoSuchElementException if an expense is not stored.
     */
    fun put(
        name: String = "Made-up trip",
        id: String = "7a1d0000-0000-4000-8000-%012d".format(names.size + 1),
        vararg expenseIds: String,
    ): CollectionRef {
        names[id] = name
        expenseIds.forEach { setMember(expenses.stored.getValue(it), id, member = true) }
        return CollectionRef(id, name)
    }

    /**
     * The stored expenses of a collection.
     *
     * Throws no exceptions.
     *
     * @param id ID of the collection.
     * @return its expenses.
     */
    fun members(id: String): List<Expense> =
        expenses.stored.values.filter { expense -> expense.collections.any { it.id == id } }

    /**
     * Puts a stored expense into a collection or takes it out. Its version stays.
     *
     * Throws no exceptions.
     *
     * @param expense the expense.
     * @param id ID of the collection, which must be stored.
     * @param member whether it is in it afterwards.
     */
    private fun setMember(expense: Expense, id: String, member: Boolean) {
        val others = expense.collections.filter { it.id != id }
        val all = if (member) others + CollectionRef(id, names.getValue(id)) else others
        expenses.stored[expense.id] = expense.copy(collections = all.sortedBy { it.name })
    }

    /**
     * Answers only for a stored collection.
     *
     * Throws no exceptions.
     *
     * @param T what the call gives.
     * @param id ID of the collection.
     * @param value makes the answer.
     * @return it, or that there is no such collection.
     */
    private fun <T> found(id: String, value: () -> T): ApiResult<T> =
        if (id in names) ApiResult.Success(value()) else ApiResult.Failure(ApiFailure.NotFound)

    /**
     * Creates a collection as `POST /collections` does.
     *
     * Throws no exceptions.
     *
     * @param id its ID.
     * @param name its name, trimmed.
     * @return the collection, or the refusal.
     */
    private fun create(id: String, name: String): ApiResult<CollectionDetails> = when {
        names[id] == name -> ApiResult.Success(details(id))
        id in names -> ApiResult.Failure(ApiFailure.CollectionIdConflict)
        else -> refusedName(id, name) ?: ApiResult.Success(details(put(name, id).id))
    }

    /**
     * Renames a collection, also in its expenses.
     *
     * Throws no exceptions.
     *
     * @param id its ID.
     * @param name the new name, trimmed.
     * @return the collection, or the refusal.
     */
    private fun rename(id: String, name: String): ApiResult<CollectionDetails> {
        if (id !in names) return ApiResult.Failure(ApiFailure.NotFound)
        refusedName(id, name)?.let { return it }
        names[id] = name
        members(id).forEach { setMember(it, id, member = true) }
        return ApiResult.Success(details(id))
    }

    /**
     * Refuses a name that is empty, too long or used by another collection.
     *
     * Throws no exceptions.
     *
     * @param id ID of the collection that is to have the name.
     * @param name the name, trimmed.
     * @return the refusal, or `null` if the name will do.
     */
    private fun refusedName(id: String, name: String): ApiResult.Failure? = when {
        name.length !in 1..MAX_COLLECTION_NAME -> ApiResult.Failure(
            ApiFailure.InvalidCollection(mapOf("name" to "Use 1 to 50 characters.")),
        )
        names.any { it.key != id && it.value.equals(name, ignoreCase = true) } ->
            ApiResult.Failure(ApiFailure.CollectionNameUsed)
        else -> null
    }

    /**
     * Puts an expense in or takes it out, for a collection and an expense that are stored.
     *
     * Throws no exceptions.
     *
     * @param id ID of the collection.
     * @param expenseId ID of the expense.
     * @param member whether it is in it afterwards.
     * @return what the collection adds up to, or that something is not there.
     */
    private fun tick(id: String, expenseId: String, member: Boolean): ApiResult<CollectionCount> {
        val expense = expenses.stored[expenseId]
        if (id !in names || expense == null) return ApiResult.Failure(ApiFailure.NotFound)
        setMember(expense, id, member)
        val now = members(id)
        return ApiResult.Success(CollectionCount(now.size, now.mine()))
    }

    /**
     * One collection with its totals.
     *
     * Throws no exceptions.
     *
     * @param id ID of a stored collection.
     * @return it.
     */
    private fun details(id: String): CollectionDetails {
        val all = members(id)
        return CollectionDetails(
            id = id,
            name = names.getValue(id),
            expenseCount = all.size,
            firstDate = all.minOfOrNull { it.date },
            lastDate = all.maxOfOrNull { it.date },
            totals = ExpenseTotals(
                all.mine(),
                all.fold(ZERO) { sum, it -> sum + it.paidAmount },
                all.fold(ZERO) { sum, it -> sum + it.pendingBackAmount },
            ),
            categories = all.groupBy { it.category }
                .map { (category, of) -> CategoryAmount(category, of.mine()) }
                .filter { it.amount.signum() > 0 }
                .sortedByDescending { it.amount },
        )
    }

    /**
     * The list, as `GET /collections` answers it.
     *
     * Throws no exceptions.
     *
     * @param filter which collections.
     * @param sort the order.
     * @return the list.
     */
    private fun list(filter: CollectionFilter, sort: ExpenseSort): CollectionList {
        val year = THIS_YEAR - filter.back
        val from = filter.from ?: LocalDate.of(
            if (filter.period == CollectionPeriod.ALL_TIME) 1900 else year, 1, 1,
        )
        val to = filter.to ?: LocalDate.of(year, 12, 31)
        val words = filter.search.split(' ').filter { it.isNotEmpty() }
        // The one created last first, which also decides between equal ones.
        val rows = names.entries.reversed().mapNotNull { (id, name) ->
            val all = members(id)
            val inPeriod = all.filter { it.date in from..to }
            val shown = filter.period == CollectionPeriod.ALL_TIME || inPeriod.isNotEmpty()
            if (!shown || !words.all { name.contains(it, ignoreCase = true) }) return@mapNotNull null
            CollectionRow(
                id = id,
                name = name,
                expenseCount = all.size,
                firstDate = all.minOfOrNull { it.date },
                lastDate = all.maxOfOrNull { it.date },
                myExpenseAmount = all.mine(),
                periodMyExpenseAmount = inPeriod.mine().takeIf { inPeriod.size < all.size },
            )
        }
        val empty = rows.filter { it.lastDate == null }
        val others = rows.filter { it.lastDate != null }
        val ordered = when (sort) {
            ExpenseSort.NEWEST -> empty + others.sortedByDescending { it.lastDate }
            ExpenseSort.OLDEST -> empty + others.sortedBy { it.lastDate }
            ExpenseSort.AMOUNT_HIGH -> rows.sortedByDescending { it.myExpenseAmount }
            ExpenseSort.AMOUNT_LOW -> rows.sortedBy { it.myExpenseAmount }
        }
        val sectioned = filter.period == CollectionPeriod.ALL_TIME && !sort.byAmount
        val sections = when {
            ordered.isEmpty() -> emptyList()
            sectioned -> ordered.groupBy { it.lastDate?.year }
                .map { (of, collections) -> CollectionSection(of, collections) }
            else -> listOf(CollectionSection(null, ordered))
        }
        val years = names.keys.flatMap { members(it) }.map { it.date.year }
        return CollectionList(
            from, to, ordered.size, sectioned, years.distinct().sortedDescending(), sections,
        )
    }

    /**
     * Counts a write that did something, so that what shows collections or expenses loads again,
     * and loses its answer if the test says so.
     *
     * Throws no exceptions.
     *
     * @param T what the write gives.
     * @param result what came of it.
     * @param count what counts the change.
     * @return [result], or that there is no connection.
     */
    private fun <T> written(
        result: ApiResult<T>,
        count: () -> Unit = { repository.changes.value++ },
    ): ApiResult<T> {
        if (result is ApiResult.Failure) return result
        count()
        if (answersToLose == 0) return result
        answersToLose--
        return ApiResult.Failure(ApiFailure.NoConnection)
    }

    /**
     * "My expenses" of these expenses.
     *
     * Throws no exceptions.
     *
     * @return their sum, with 2 decimals.
     */
    private fun List<Expense>.mine(): BigDecimal = fold(ZERO) { sum, it -> sum + it.myExpenseAmount }

    /** What the sums start from. */
    private companion object {
        val ZERO = BigDecimal("0.00")
    }
}
