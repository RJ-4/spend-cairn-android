package io.github.rj_4.spendcairn.ui.collections

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.CollectionFilter
import io.github.rj_4.spendcairn.data.CollectionList
import io.github.rj_4.spendcairn.data.ExpenseSort
import java.time.LocalDate

/**
 * What the list of collections shows.
 *
 * @property today the date in India when the list was last asked for. The year of a date that is
 *   not in this one is written.
 * @property filter which collections the list shows.
 * @property content what the server answered for [filter].
 * @property typed the text of the search box. It becomes the search of [filter] when the user
 *   stops typing (COL-9).
 * @property searching whether the search box is open, over the title.
 * @property sort the order of the list (COL-8).
 * @property expenseYears the years with an expense in any collection, as the last answer said, for
 *   the panel of periods.
 */
data class CollectionsState(
    val today: LocalDate,
    val filter: CollectionFilter = CollectionFilter(),
    val content: CollectionsContent = CollectionsContent.Loading,
    val typed: String = filter.search,
    val searching: Boolean = typed.isNotEmpty(),
    val sort: ExpenseSort = ExpenseSort.NEWEST,
    val expenseYears: List<Int> = emptyList(),
)

/** The collections, or why there are none to show yet. */
sealed interface CollectionsContent {
    /** Waiting for the answer. */
    data object Loading : CollectionsContent

    /**
     * The list did not arrive.
     *
     * @property failure why it did not.
     */
    data class Failed(val failure: ApiFailure) : CollectionsContent

    /**
     * The list has arrived.
     *
     * @property list the server's answer, which has no pages.
     */
    data class Loaded(val list: CollectionList) : CollectionsContent
}
