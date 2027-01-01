@file:UseSerializers(AmountSerializer::class, DateSerializer::class)

package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * Which period the breakdown shows (ANA-1). The periods are those of the expense list, and the
 * server works out their days.
 *
 * @property period the kind of period.
 * @property from first day, only with [ListPeriod.CUSTOM]. It must not be after [to].
 * @property to last day, only with [ListPeriod.CUSTOM].
 * @throws IllegalArgumentException if a custom period lacks a date, or another period has one.
 */
data class ReportPeriod(
    val period: ListPeriod = ListPeriod.CURRENT_MONTH,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
) {
    init {
        val custom = period == ListPeriod.CUSTOM
        require((from != null) == custom && (to != null) == custom) {
            "A custom period, and only that, has both dates"
        }
    }
}

/**
 * One category's part of a view.
 *
 * @property category the category.
 * @property amount the server's total of it.
 * @property percentage the server's part of the view's total, as text with one decimal, such as
 *   `37.3`.
 */
@Serializable
data class CategoryShare(
    val category: Category,
    val amount: BigDecimal,
    val percentage: String,
)

/**
 * One view of a breakdown, "My expenses" or "Total paid" (ANA-6).
 *
 * @property total the server's total of the period.
 * @property categories the categories with an amount, largest first.
 */
@Serializable
data class BreakdownTotals(
    val total: BigDecimal,
    val categories: List<CategoryShare>,
)

/**
 * The breakdown of a period by category, all of it worked out by the server (MON-10).
 *
 * @property from first day of the period.
 * @property to last day of the period.
 * @property hasExpenses whether the period has any expense.
 * @property myExpenses the "My expenses" view.
 * @property totalPaid the "Total paid" view.
 */
@Serializable
data class Breakdown(
    val from: LocalDate,
    val to: LocalDate,
    val hasExpenses: Boolean,
    val myExpenses: BreakdownTotals,
    val totalPaid: BreakdownTotals,
)
