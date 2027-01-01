package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/**
 * A short answer of `GET /reports/trend` with made-up amounts, as the server writes it. Its totals
 * are not what its days and months add up to, so that a test sees when the app calculates instead
 * of showing them.
 */
const val TREND_JSON = """{
  "month": "2026-02",
  "from": "2026-02-01",
  "to": "2026-02-02",
  "days": [
    { "date": "2026-02-01", "myExpenseAmount": "860.00", "totalPaidAmount": "900.00" },
    { "date": "2026-02-02", "myExpenseAmount": "0.00", "totalPaidAmount": "0.50" }
  ],
  "dayTotals": { "myExpenseAmount": "999.00", "totalPaidAmount": "1999.50" },
  "months": [
    { "month": "2026-01", "myExpenseAmount": "41200.00", "totalPaidAmount": "41300.00" },
    { "month": "2026-02", "myExpenseAmount": "860.00", "totalPaidAmount": "900.50" }
  ],
  "yearTotals": { "myExpenseAmount": "50000.00", "totalPaidAmount": "60000.00" }
}"""

/**
 * The trend that [TREND_JSON] describes.
 *
 * Throws no exceptions.
 *
 * @return the trend.
 */
fun shortTrend() = Trend(
    month = YearMonth.of(2026, 2),
    from = LocalDate.of(2026, 2, 1),
    to = LocalDate.of(2026, 2, 2),
    days = listOf(
        madeUpDay(LocalDate.of(2026, 2, 1), "860.00", "900.00"),
        madeUpDay(LocalDate.of(2026, 2, 2), "0.00", "0.50"),
    ),
    dayTotals = madeUpTotals("999.00", "1999.50"),
    months = listOf(
        madeUpMonth(YearMonth.of(2026, 1), "41200.00", "41300.00"),
        madeUpMonth(YearMonth.of(2026, 2), "860.00", "900.50"),
    ),
    yearTotals = madeUpTotals("50000.00", "60000.00"),
)

/** "My expenses" of each day of December 2026 to the 23rd, as in the design. */
private val DECEMBER = listOf(
    18000, 0, 860, 0, 2800, 518, 1500, 0, 900, 245, 1800, 930, 2300, 612, 12500, 735, 468, 1200,
    1800, 870, 1000, 2600, 636,
)

/** "My expenses" of January to November 2026, as in the design. */
private val YEAR = listOf(
    41200, 38950, 52300, 39800, 44100, 56700, 40350, 43800, 55200, 61400, 44870,
)

/**
 * The trend of December 2026 up to the 23rd, with the made-up amounts of the design. "Total paid"
 * is 100 more than "My expenses" on every day and month that has any. Change it with `copy`.
 *
 * Throws no exceptions.
 *
 * @return the trend.
 */
fun madeUpTrend() = Trend(
    month = YearMonth.of(2026, 12),
    from = LocalDate.of(2026, 12, 1),
    to = LocalDate.of(2026, 12, 23),
    days = DECEMBER.mapIndexed { index, amount ->
        val paid = if (amount == 0) 0 else amount + 100
        madeUpDay(LocalDate.of(2026, 12, index + 1), "$amount", "$paid")
    },
    dayTotals = madeUpTotals("52423.50", "55803.50"),
    months = YEAR.mapIndexed { index, amount ->
        madeUpMonth(YearMonth.of(2026, index + 1), "$amount", "${amount + 100}")
    } + madeUpMonth(YearMonth.of(2026, 12), "52423.50", "55803.50"),
    yearTotals = madeUpTotals("571093.50", "575573.50"),
)

/**
 * A made-up day, for tests.
 *
 * Throws no exceptions.
 *
 * @param date the day.
 * @param mine its "My expenses".
 * @param paid its "Total paid".
 * @return the day.
 */
fun madeUpDay(date: LocalDate, mine: String, paid: String) =
    TrendDay(date, BigDecimal(mine), BigDecimal(paid))

/**
 * A made-up month, for tests.
 *
 * Throws no exceptions.
 *
 * @param month the month.
 * @param mine its "My expenses".
 * @param paid its "Total paid".
 * @return the month.
 */
fun madeUpMonth(month: YearMonth, mine: String, paid: String) =
    TrendMonth(month, BigDecimal(mine), BigDecimal(paid))

/**
 * Made-up totals, for tests.
 *
 * Throws no exceptions.
 *
 * @param mine the total of "My expenses".
 * @param paid the total of "Total paid".
 * @return the totals.
 */
fun madeUpTotals(mine: String, paid: String) = TrendTotals(BigDecimal(mine), BigDecimal(paid))
