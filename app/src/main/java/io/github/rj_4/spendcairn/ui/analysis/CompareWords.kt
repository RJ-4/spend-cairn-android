package io.github.rj_4.spendcairn.ui.analysis

import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.DAY_AND_MONTH
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

// How the Compare tab writes months, days, changes and percentages. It only writes what the server
// sent: every total, change, percentage and day comes from there (MON-10).

/**
 * A change with its sign, which says without colour whether spending went up or down (UX-2).
 *
 * @param change the server's change in rupees.
 * @return such as `+₹675`, `-₹325.50` or `₹0`.
 * @throws ArithmeticException if the change has a part smaller than a paisa.
 */
internal fun changeText(change: BigDecimal): String {
    val sign = when {
        change.signum() > 0 -> "+"
        change.signum() < 0 -> "-"
        else -> ""
    }
    return sign + formatAmount(change.abs())
}

/**
 * A percentage with its sign.
 *
 * Throws no exceptions.
 *
 * @param percentage the server's percentage, such as `24.6`, `-8.4` or `0.0`.
 * @return such as `+24.6%`, `-8.4%` or `0.0%`.
 */
internal fun percentageText(percentage: String): String =
    if (percentage.startsWith("-") || percentage == "0.0") "$percentage%" else "+$percentage%"

/**
 * What the month is compared with, as the bar and the panel write it. The year is left out when it
 * is the month's own.
 *
 * Throws no exceptions.
 *
 * @param other the month that is compared with.
 * @param month the chosen month.
 * @return such as `With November` or `With December 2025`.
 */
internal fun withText(other: YearMonth, month: YearMonth): String {
    val format = if (other.year == month.year) MONTH_NAME else MONTH_AND_YEAR
    return "With ${format.format(other)}"
}

/**
 * The name of a month at the top of its column. It has the year when both columns are the same
 * month of the year.
 *
 * Throws no exceptions.
 *
 * @param month the month of the column.
 * @param other the month of the other column.
 * @return such as `Dec` or `Dec 2025`.
 */
internal fun columnText(month: YearMonth, other: YearMonth): String =
    if (month.month == other.month) {
        "${SHORT_MONTH.format(month)} ${month.year}"
    } else {
        SHORT_MONTH.format(month)
    }

/**
 * The two spans of days that are compared, such as `1-23 Dec compared with 1-23 Nov`. Both have
 * their years when the years differ.
 *
 * Throws no exceptions.
 *
 * @param from first day of the chosen month that counts, as the server says.
 * @param to its last day that counts.
 * @param withFrom first day of the other month that counts.
 * @param withTo its last day that counts.
 * @return the two spans.
 */
internal fun comparedText(
    from: LocalDate,
    to: LocalDate,
    withFrom: LocalDate,
    withTo: LocalDate,
): String {
    val sameYear = from.year == withFrom.year
    val span = { first: LocalDate, last: LocalDate ->
        when {
            !sameYear -> spanText(first, last)
            first == last -> DAY_AND_MONTH.format(last)
            else -> "${first.dayOfMonth}-${DAY_AND_MONTH.format(last)}"
        }
    }
    return "${span(from, to)} compared with ${span(withFrom, withTo)}"
}
