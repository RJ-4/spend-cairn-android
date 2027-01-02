package io.github.rj_4.spendcairn.ui.list

import androidx.annotation.StringRes
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.ui.expense.DAY_AND_MONTH
import io.github.rj_4.spendcairn.ui.expense.PeriodChoice
import io.github.rj_4.spendcairn.ui.expense.PeriodKind
import io.github.rj_4.spendcairn.ui.expense.WHOLE_DATE
import io.github.rj_4.spendcairn.ui.expense.back
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// The app's words are English, so dates are written in English whatever the phone's language is.

private val MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
private val MONTH_AND_YEAR = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

/** The name of a period, as the app shows it. Throws no exceptions. */
@get:StringRes
internal val ListPeriod.label: Int
    get() = when (this) {
        ListPeriod.CURRENT_MONTH -> R.string.period_current_month
        ListPeriod.PREVIOUS_MONTH -> R.string.period_previous_month
        ListPeriod.CURRENT_YEAR -> R.string.period_current_year
        ListPeriod.LAST_YEAR -> R.string.period_previous_year
        ListPeriod.ALL_TIME -> R.string.period_all_time
        ListPeriod.CUSTOM -> R.string.period_custom
    }

/** The kind of the panel of periods that a period of the list is. Throws no exceptions. */
internal val ListPeriod.kind: PeriodKind
    get() = when (this) {
        ListPeriod.CURRENT_MONTH, ListPeriod.PREVIOUS_MONTH -> PeriodKind.MONTH
        ListPeriod.CURRENT_YEAR, ListPeriod.LAST_YEAR -> PeriodKind.YEAR
        ListPeriod.ALL_TIME -> PeriodKind.ALL_TIME
        ListPeriod.CUSTOM -> PeriodKind.CUSTOM
    }

/**
 * The same filter with another period.
 *
 * Throws no exceptions.
 *
 * @param choice the period that the user chose.
 * @param today the current date in India, which a month or year is counted from.
 * @return the filter, with the same categories and search.
 */
internal fun ExpenseFilter.withPeriod(choice: PeriodChoice, today: LocalDate): ExpenseFilter {
    val period = when (choice) {
        is PeriodChoice.Month -> ListPeriod.CURRENT_MONTH
        is PeriodChoice.Year -> ListPeriod.CURRENT_YEAR
        is PeriodChoice.Custom -> ListPeriod.CUSTOM
        PeriodChoice.AllTime -> ListPeriod.ALL_TIME
    }
    val custom = choice as? PeriodChoice.Custom
    return ExpenseFilter(period, categories, custom?.from, custom?.to, search, choice.back(today))
}

/**
 * The month of a day heading. A day of another year says which one.
 *
 * Throws no exceptions.
 *
 * @param date the day.
 * @param today the current date.
 * @return such as `Dec`, or `Dec 2025`.
 */
internal fun monthText(date: LocalDate, today: LocalDate): String =
    (if (date.year == today.year) MONTH else MONTH_AND_YEAR).format(date)

/**
 * The short name of a day of the week.
 *
 * Throws no exceptions.
 *
 * @param date the day.
 * @return such as `Wed`.
 */
internal fun weekdayText(date: LocalDate): String = WEEKDAY.format(date)

/**
 * Two chosen dates as one text, with the year once if both have the same one.
 *
 * Throws no exceptions.
 *
 * @param from first day.
 * @param to last day, not before [from].
 * @return such as `1 Apr - 23 Dec 2026`, or `23 Dec 2026` when both are the same day.
 */
internal fun datesText(from: LocalDate, to: LocalDate): String = when {
    from == to -> WHOLE_DATE.format(to)
    from.year == to.year -> "${DAY_AND_MONTH.format(from)} - ${WHOLE_DATE.format(to)}"
    else -> "${WHOLE_DATE.format(from)} - ${WHOLE_DATE.format(to)}"
}

/**
 * The letter of the user's avatar.
 *
 * Throws no exceptions.
 *
 * @param name the display name.
 * @return its first character as a capital, or `?` for a blank name.
 */
internal fun initialOf(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    // A whole code point, so that a character made of two UTF-16 units is not cut in half.
    return String(Character.toChars(trimmed.codePointAt(0))).uppercase(Locale.ENGLISH)
}
