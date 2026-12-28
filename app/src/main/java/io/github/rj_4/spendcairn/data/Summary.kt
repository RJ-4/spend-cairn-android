@file:UseSerializers(AmountSerializer::class, DateSerializer::class)

package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** The periods of the home screen (HOME-1), as `GET /reports/summary` names them. */
enum class SummaryPeriod {
    WEEK,
    CURRENT_MONTH,
    CURRENT_YEAR,

    /** Two dates that the user chooses, both included. */
    CUSTOM,
}

/**
 * Which period the home screen shows (HOME-1). The server works out its days.
 *
 * @property period the kind of period.
 * @property back how many weeks, months or years before the current one. 0 is the current one.
 * @property from first day, only with [SummaryPeriod.CUSTOM]. It must not be after [to].
 * @property to last day, only with [SummaryPeriod.CUSTOM].
 * @throws IllegalArgumentException if a custom period lacks a date or counts back, or another
 *   period has a date or counts forward.
 */
data class SummaryFilter(
    val period: SummaryPeriod = SummaryPeriod.CURRENT_MONTH,
    val back: Int = 0,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
) {
    init {
        val custom = period == SummaryPeriod.CUSTOM
        require((from != null) == custom && (to != null) == custom) {
            "A custom period, and only that, has both dates"
        }
        require(back >= 0 && (!custom || back == 0)) { "Only a named period counts back" }
    }
}

/**
 * What one category adds up to in a period.
 *
 * @property category the category.
 * @property amount the server's total of it.
 */
@Serializable
data class CategoryAmount(
    val category: Category,
    val amount: BigDecimal,
)

/**
 * What the home screen shows for a period, all of it worked out by the server (MON-10).
 *
 * @property from first day of the period.
 * @property to last day of the period.
 * @property hasExpenses whether the period has any expense (HOME-6).
 * @property totals the totals of the period (HOME-2).
 * @property myExpenseCategories "My expenses" by category, largest first, without zeros (HOME-4).
 * @property totalPaidCategories "Total paid" by category, in the same way.
 */
@Serializable
data class Summary(
    val from: LocalDate,
    val to: LocalDate,
    val hasExpenses: Boolean,
    val totals: ExpenseTotals,
    val myExpenseCategories: List<CategoryAmount>,
    val totalPaidCategories: List<CategoryAmount>,
)
