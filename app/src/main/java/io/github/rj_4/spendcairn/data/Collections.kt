@file:UseSerializers(AmountSerializer::class, DateSerializer::class)

package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** The longest name of a collection, after the spaces around it are removed (COL-1). */
const val MAX_COLLECTION_NAME = 50

/**
 * A collection as an expense names it.
 *
 * @property id its UUID.
 * @property name its name.
 */
@Serializable
data class CollectionRef(val id: String, val name: String)

/** The periods of the list of collections (COL-5), in the order the panel shows. */
enum class CollectionPeriod {
    CURRENT_YEAR,

    /** Two dates that the user chooses, both included. */
    CUSTOM,

    /** Every collection, also the empty ones. */
    ALL_TIME,
}

/**
 * Which collections the list shows (COL-5, COL-9).
 *
 * @property period the period. The server works out its days.
 * @property back how many years before the current one, only with [CollectionPeriod.CURRENT_YEAR].
 * @property from first day, only with [CollectionPeriod.CUSTOM]. It must not be after [to].
 * @property to last day, only with [CollectionPeriod.CUSTOM].
 * @property search words that the name must hold. Empty means no search. The server matches.
 * @throws IllegalArgumentException if a custom period lacks a date, another period has one,
 *   another period than a year counts back, or [back] is below 0.
 */
data class CollectionFilter(
    val period: CollectionPeriod = CollectionPeriod.ALL_TIME,
    val back: Int = 0,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val search: String = "",
) {
    init {
        val custom = period == CollectionPeriod.CUSTOM
        require((from != null) == custom && (to != null) == custom) {
            "A custom period, and only that, has both dates"
        }
        require(back >= 0 && (period == CollectionPeriod.CURRENT_YEAR || back == 0)) {
            "Only a year counts back"
        }
    }
}

/**
 * One row of the list of collections.
 *
 * @property id its UUID.
 * @property name its name.
 * @property expenseCount how many expenses it has.
 * @property firstDate the day of its oldest expense, or `null` when it is empty.
 * @property lastDate the day of its latest expense, or `null` when it is empty.
 * @property myExpenseAmount "My expenses" of all its expenses.
 * @property periodMyExpenseAmount "My expenses" of the expenses in the period, if it has others
 *   outside it, otherwise `null` (COL-6).
 */
@Serializable
data class CollectionRow(
    val id: String,
    val name: String,
    val expenseCount: Int,
    val firstDate: LocalDate? = null,
    val lastDate: LocalDate? = null,
    val myExpenseAmount: BigDecimal,
    val periodMyExpenseAmount: BigDecimal? = null,
)

/**
 * A part of the list of collections (COL-7).
 *
 * @property year year of the latest expense of its collections, or `null`: for the empty ones, and
 *   for the only section of a list that is not separated by year.
 * @property collections its collections, in order.
 */
@Serializable
data class CollectionSection(val year: Int? = null, val collections: List<CollectionRow>)

/**
 * The whole list of collections, which has no pages.
 *
 * @property from first day of the period.
 * @property to last day of the period.
 * @property count how many collections are in all sections.
 * @property sectioned whether the sections are years (COL-7).
 * @property expenseYears the years with an expense in any collection, newest first, whatever the
 *   period and search, for the panel of periods.
 * @property sections the collections. Empty when there are none.
 */
@Serializable
data class CollectionList(
    val from: LocalDate,
    val to: LocalDate,
    val count: Int,
    val sectioned: Boolean,
    val expenseYears: List<Int>,
    val sections: List<CollectionSection>,
)

/**
 * One collection with its totals (COL-10). Its expenses are read with the expense list, with
 * [ExpenseFilter.collection] and [ListPeriod.ALL_TIME].
 *
 * @property id its UUID.
 * @property name its name.
 * @property expenseCount how many expenses it has.
 * @property firstDate the day of its oldest expense, or `null` when it is empty.
 * @property lastDate the day of its latest expense, or `null` when it is empty.
 * @property totals the three totals.
 * @property categories "My expenses" by category, largest first, without zeros.
 */
@Serializable
data class CollectionDetails(
    val id: String,
    val name: String,
    val expenseCount: Int,
    val firstDate: LocalDate? = null,
    val lastDate: LocalDate? = null,
    val totals: ExpenseTotals,
    val categories: List<CategoryAmount>,
)

/**
 * What a collection adds up to after an expense was put in or taken out (COL-11).
 *
 * @property expenseCount how many expenses it has.
 * @property myExpenseAmount "My expenses" of them.
 */
@Serializable
data class CollectionCount(val expenseCount: Int, val myExpenseAmount: BigDecimal)

/**
 * The body that creates a collection.
 *
 * @property id a new UUID. Sending the same one with the same name again creates nothing.
 * @property name its name.
 */
@Serializable
data class NewCollection(val id: String, val name: String)

/**
 * The body that renames a collection.
 *
 * @property name the new name.
 */
@Serializable
data class CollectionName(val name: String)
