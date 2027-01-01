@file:UseSerializers(AmountSerializer::class, DateSerializer::class, MonthSerializer::class)

package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * How one category changed between the two months (ANA-3, ANA-5). All of it is the server's.
 *
 * @property category the category.
 * @property amount its total in the chosen month.
 * @property withAmount its total in the month it is compared with.
 * @property change [amount] less [withAmount].
 * @property percentage the change as a share of [withAmount], as text with one decimal, such as
 *   `-8.4`, or `null` if [withAmount] is 0.
 */
@Serializable
data class CategoryChange(
    val category: Category,
    val amount: BigDecimal,
    val withAmount: BigDecimal,
    @Serializable(with = SignedAmountSerializer::class) val change: BigDecimal,
    val percentage: String?,
)

/**
 * One view of a comparison, "My expenses" or "Total paid" (ANA-6).
 *
 * @property total the total of the chosen month.
 * @property withTotal the total of the month it is compared with.
 * @property change [total] less [withTotal].
 * @property percentage the change as a share of [withTotal], or `null` if that is 0.
 * @property categories the categories with an amount in either month, in the server's order.
 */
@Serializable
data class ComparisonTotals(
    val total: BigDecimal,
    val withTotal: BigDecimal,
    @Serializable(with = SignedAmountSerializer::class) val change: BigDecimal,
    val percentage: String?,
    val categories: List<CategoryChange>,
)

/**
 * A month compared with another one, all of it worked out by the server (ANA-3 to ANA-6, MON-10).
 *
 * @property month the chosen month.
 * @property with the month it is compared with.
 * @property from first day of [month] that counts.
 * @property to last day of [month] that counts.
 * @property withFrom first day of [with] that counts.
 * @property withTo last day of [with] that counts.
 * @property hasEarlierData whether any expense is in [withFrom] to [withTo] (ANA-5).
 * @property otherYears the same month of earlier years that has any expense, newest first.
 * @property myExpenses the "My expenses" view.
 * @property totalPaid the "Total paid" view.
 */
@Serializable
data class Comparison(
    val month: YearMonth,
    val with: YearMonth,
    val from: LocalDate,
    val to: LocalDate,
    val withFrom: LocalDate,
    val withTo: LocalDate,
    val hasEarlierData: Boolean,
    val otherYears: List<YearMonth>,
    val myExpenses: ComparisonTotals,
    val totalPaid: ComparisonTotals,
)
