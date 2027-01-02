package io.github.rj_4.spendcairn.ui.list

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpensePage
import io.github.rj_4.spendcairn.data.ExpenseSort
import java.math.BigDecimal
import java.time.LocalDate

/**
 * What the expense list and its filter screen show.
 *
 * @property today the date in India when the list was last asked for. "Today" and "Yesterday" in
 *   the list count from it.
 * @property filter which expenses the list shows.
 * @property content what the server answered for [filter].
 * @property typed the text of the search field. It becomes the search of [filter] when the user
 *   stops typing (LIST-6).
 * @property sort the order of the list (LIST-7). It is not part of [filter], so it stays when the
 *   filter changes or is cleared.
 * @property draft what the filter screen holds, or `null` when it is closed.
 * @property choosingDates whether the date picker is open over the filter screen. It is kept here
 *   with [draft], so that both are gone together when Android ends the app.
 */
data class ExpenseListState(
    val today: LocalDate,
    val filter: ExpenseFilter = ExpenseFilter(),
    val content: ListContent = ListContent.Loading,
    val draft: ExpenseFilter? = null,
    val choosingDates: Boolean = false,
    val typed: String = filter.search,
    val sort: ExpenseSort = ExpenseSort.NEWEST,
)

/** The expenses of the list, or why there are none to show yet. */
sealed interface ListContent {
    /** Waiting for the first page. */
    data object Loading : ListContent

    /**
     * The first page did not arrive.
     *
     * @property failure why it did not.
     */
    data class Failed(val failure: ApiFailure) : ListContent

    /**
     * The pages that have arrived.
     *
     * @property expenses their expenses, in the order of the list, each one once.
     * @property latest the newest answer of the server. Its totals are the ones to show, and it
     *   says whether there is a further page.
     * @property dayTotals the server's total of each date (LIST-5), from all pages that have
     *   arrived. A date that no page gave a total for is not in it.
     * @property loadingMore whether a further page is being asked for.
     * @property moreFailure why the last further page did not arrive, or `null`.
     */
    data class Loaded(
        val expenses: List<Expense>,
        val latest: ExpensePage,
        val dayTotals: Map<LocalDate, BigDecimal>,
        val loadingMore: Boolean = false,
        val moreFailure: ApiFailure? = null,
    ) : ListContent
}
