package io.github.rj_4.spendcairn.ui.home

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.SummaryFilter
import io.github.rj_4.spendcairn.data.SummaryPeriod
import io.github.rj_4.spendcairn.ui.list.datesText
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.sqrt

// The app's words are English, so dates are written in English whatever the phone's language is.

private val MONTH_AND_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/**
 * The named periods of the panel, in its order (HOME-1). "Custom date range" comes after them.
 *
 * @property label the string of its name.
 * @property filter the period.
 */
internal enum class PeriodOption(@StringRes val label: Int, val filter: SummaryFilter) {
    CURRENT_WEEK(R.string.home_current_week, SummaryFilter(SummaryPeriod.WEEK)),
    PREVIOUS_WEEK(R.string.home_previous_week, SummaryFilter(SummaryPeriod.WEEK, back = 1)),
    CURRENT_MONTH(R.string.period_current_month, SummaryFilter(SummaryPeriod.CURRENT_MONTH)),
    PREVIOUS_MONTH(
        R.string.home_previous_month,
        SummaryFilter(SummaryPeriod.CURRENT_MONTH, back = 1),
    ),
    CURRENT_YEAR(R.string.period_current_year, SummaryFilter(SummaryPeriod.CURRENT_YEAR)),
    PREVIOUS_YEAR(R.string.home_previous_year, SummaryFilter(SummaryPeriod.CURRENT_YEAR, back = 1)),
    ALL_TIME(R.string.period_all_time, SummaryFilter(SummaryPeriod.ALL_TIME)),
}

/**
 * The string that names a period by how far back it is, for one further back than "previous".
 *
 * Throws no exceptions.
 *
 * @param period the kind of period.
 * @return the plural, or `null` for a period that has no earlier one.
 */
@PluralsRes
internal fun agoText(period: SummaryPeriod): Int? = when (period) {
    SummaryPeriod.WEEK -> R.plurals.home_weeks_ago
    SummaryPeriod.CURRENT_MONTH -> R.plurals.home_months_ago
    SummaryPeriod.CURRENT_YEAR -> R.plurals.home_years_ago
    SummaryPeriod.ALL_TIME, SummaryPeriod.CUSTOM -> null
}

/**
 * The title of a period whose days are known: a month and a year by their names, a week and a
 * custom period by their dates. "All time" is not titled by its days, but by its name.
 *
 * Throws no exceptions.
 *
 * @param period the kind of period.
 * @param from its first day, as the server or the user says.
 * @param to its last day, not before [from].
 * @return such as `December 2026`, `2026` or `21 Dec - 27 Dec 2026`, or `null` for "All time".
 */
internal fun periodText(period: SummaryPeriod, from: LocalDate, to: LocalDate): String? =
    when (period) {
        SummaryPeriod.CURRENT_MONTH -> MONTH_AND_YEAR.format(from)
        SummaryPeriod.CURRENT_YEAR -> from.year.toString()
        SummaryPeriod.WEEK, SummaryPeriod.CUSTOM -> datesText(from, to)
        SummaryPeriod.ALL_TIME -> null
    }

/**
 * How wide a category's stone is drawn, as a part of the largest one: the square root of its part
 * of the largest amount, so that small categories stay visible. It is a ratio for a drawing, and
 * never an amount, so floating point is fine.
 *
 * Throws no exceptions.
 *
 * @param amount the category's total.
 * @param largest the largest category's total.
 * @return from 0 to 1.
 */
internal fun stonePart(amount: BigDecimal, largest: BigDecimal): Float {
    if (largest.signum() <= 0) return 0f
    return sqrt(amount.toDouble() / largest.toDouble()).toFloat().coerceIn(0f, 1f)
}
