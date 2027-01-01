package io.github.rj_4.spendcairn.ui.analysis

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// How the Trend tab writes months, days and short amounts, and how dark and long it draws them.
// None of it is a total: every amount that is added up comes from the server (MON-10).

/** A month with its year, such as `December 2026`. */
internal val MONTH_AND_YEAR: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/** The name of a month, such as `December`. */
internal val MONTH_NAME: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)

/** The short name of a month, such as `Dec`. */
internal val SHORT_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

/** A day as TalkBack says it, such as `Tuesday, 1 December`. */
internal val SAID_DAY: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)

/** A day in the list of days, such as `Tue 1 Dec`. */
internal val LISTED_DAY: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

private val THOUSAND = BigDecimal("1000")
private val LAKH = BigDecimal("100000")
private val CRORE = BigDecimal("10000000")

/** The units of a short amount, smallest first: what one of it is, and its letter. */
private val UNITS = listOf(THOUSAND to "k", LAKH to "L", CRORE to "Cr")

/** The amounts from which a day gets the shades 2, 3 and 4, as in the design. */
private val SHADE_STARTS = listOf("500", "1500", "5000").map(::BigDecimal)

/**
 * An amount in a few characters for a day of the calendar, such as `860`, `1.5k`, `1.2L` or `3Cr`.
 * It is rounded half up: whole rupees below a thousand, else one decimal of the unit. TalkBack and
 * the list of days say the exact amount.
 *
 * Throws no exceptions.
 *
 * @param amount the amount in rupees, 0 or more.
 * @return the short text. An amount above 0 is never written as `0`.
 */
internal fun shortAmount(amount: BigDecimal): String {
    if (amount.signum() == 0) return "0"
    val rupees = amount.setScale(0, RoundingMode.HALF_UP)
    if (rupees.signum() == 0) return "<1"
    if (rupees < THOUSAND) return rupees.toPlainString()
    // The first unit in which the rounded number stays below the next unit, so 99,960 is 1L.
    UNITS.forEachIndexed { index, (size, letter) ->
        val number = amount.divide(size, 1, RoundingMode.HALF_UP)
        val next = UNITS.getOrNull(index + 1)?.first
        if (next == null || number * size < next) {
            return number.stripTrailingZeros().toPlainString() + letter
        }
    }
    error("The last unit takes every amount")
}

/**
 * How dark a day of the calendar is, from its amount. The amount is written on the day too, so
 * the shade is never the only sign (UX-2).
 *
 * Throws no exceptions.
 *
 * @param amount what was spent that day.
 * @return 0 for nothing, else 1 to 4.
 */
internal fun shadeStep(amount: BigDecimal): Int =
    if (amount.signum() == 0) 0 else 1 + SHADE_STARTS.count { amount >= it }

/**
 * How long a month's bar is drawn, as a part of the longest. It is a ratio for a drawing, and
 * never an amount.
 *
 * Throws no exceptions.
 *
 * @param amount the month's total.
 * @param largest the largest total of the months.
 * @return from 0 to 1, and 0 if [largest] is 0.
 */
internal fun monthPart(amount: BigDecimal, largest: BigDecimal): Float =
    if (largest.signum() == 0) {
        0f
    } else {
        amount.divide(largest, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    }

/**
 * How many empty places the calendar has before the first day, because its weeks start on Monday.
 *
 * Throws no exceptions.
 *
 * @param month the month of the calendar.
 * @return from 0 to 6.
 */
internal fun daysBefore(month: YearMonth): Int = month.atDay(1).dayOfWeek.value - 1
