@file:UseSerializers(AmountSerializer::class, DateSerializer::class, MonthSerializer::class)

package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * Both views of what was spent on one day (ANA-6).
 *
 * @property date the day.
 * @property myExpenseAmount the server's total of "My expenses".
 * @property totalPaidAmount the server's total of "Total paid".
 */
@Serializable
data class TrendDay(
    val date: LocalDate,
    val myExpenseAmount: BigDecimal,
    val totalPaidAmount: BigDecimal,
)

/**
 * Both views of what was spent in one month (ANA-6).
 *
 * @property month the month.
 * @property myExpenseAmount the server's total of "My expenses".
 * @property totalPaidAmount the server's total of "Total paid".
 */
@Serializable
data class TrendMonth(
    val month: YearMonth,
    val myExpenseAmount: BigDecimal,
    val totalPaidAmount: BigDecimal,
)

/**
 * Both views of a total of several days or months (ANA-6).
 *
 * @property myExpenseAmount the server's total of "My expenses".
 * @property totalPaidAmount the server's total of "Total paid".
 */
@Serializable
data class TrendTotals(
    val myExpenseAmount: BigDecimal,
    val totalPaidAmount: BigDecimal,
)

/**
 * The days of a month and the months of its year, all of it worked out by the server (ANA-2,
 * MON-10).
 *
 * @property month the month of the days.
 * @property from its first day.
 * @property to its last day, or today in the current month.
 * @property days every day from [from] to [to], also those without expenses.
 * @property dayTotals the totals of [days].
 * @property months the months of the year, to the current month in the current year.
 * @property yearTotals the totals of [months].
 */
@Serializable
data class Trend(
    val month: YearMonth,
    val from: LocalDate,
    val to: LocalDate,
    val days: List<TrendDay>,
    val dayTotals: TrendTotals,
    val months: List<TrendMonth>,
    val yearTotals: TrendTotals,
)
