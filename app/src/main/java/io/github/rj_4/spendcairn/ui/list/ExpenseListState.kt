package io.github.rj_4.spendcairn.ui.list

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpensePage

/**
 * What the expense list and its filter screen show.
 *
 * @property filter which expenses the list shows.
 * @property content what the server answered for [filter].
 * @property draft what the filter screen holds, or `null` when it is closed.
 */
data class ExpenseListState(
    val filter: ExpenseFilter = ExpenseFilter(),
    val content: ListContent = ListContent.Loading,
    val draft: ExpenseFilter? = null,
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
     * @property expenses their expenses, newest first, each one once.
     * @property latest the newest answer of the server. Its totals are the ones to show, and it
     *   says whether there is a further page.
     * @property loadingMore whether a further page is being asked for.
     * @property moreFailure why the last further page did not arrive, or `null`.
     */
    data class Loaded(
        val expenses: List<Expense>,
        val latest: ExpensePage,
        val loadingMore: Boolean = false,
        val moreFailure: ApiFailure? = null,
    ) : ListContent
}
