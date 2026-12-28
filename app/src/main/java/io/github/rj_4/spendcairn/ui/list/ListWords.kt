package io.github.rj_4.spendcairn.ui.list

import androidx.annotation.StringRes
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ListPeriod
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// The app's words are English, so dates are written in English whatever the phone's language is.

private val MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
private val MONTH_AND_YEAR = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
private val DAY_AND_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val WHOLE_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

/** The date picker counts in milliseconds from the start of 1970 in UTC. */
private const val MILLIS_PER_DAY = 86_400_000L

/** The name of a period, as the app shows it. Throws no exceptions. */
@get:StringRes
internal val ListPeriod.label: Int
    get() = when (this) {
        ListPeriod.TODAY -> R.string.period_today
        ListPeriod.CURRENT_MONTH -> R.string.period_current_month
        ListPeriod.CURRENT_YEAR -> R.string.period_current_year
        ListPeriod.LAST_YEAR -> R.string.period_last_year
        ListPeriod.LAST_12_MONTHS -> R.string.period_last_12_months
        ListPeriod.CURRENT_FINANCIAL_YEAR -> R.string.period_current_financial_year
        ListPeriod.LAST_FINANCIAL_YEAR -> R.string.period_last_financial_year
        ListPeriod.CUSTOM -> R.string.period_custom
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

/**
 * A date as the date picker takes it.
 *
 * @return the start of that date in UTC, in milliseconds.
 * @throws ArithmeticException for a date hundreds of millions of years away.
 */
internal fun LocalDate.toPickerMillis(): Long = Math.multiplyExact(toEpochDay(), MILLIS_PER_DAY)

/**
 * A date as the date picker gives it.
 *
 * @param millis a moment of that date in UTC, in milliseconds.
 * @return the date.
 * @throws java.time.DateTimeException for a moment hundreds of millions of years away.
 */
internal fun dateFromPicker(millis: Long): LocalDate =
    LocalDate.ofEpochDay(Math.floorDiv(millis, MILLIS_PER_DAY))
