package io.github.rj_4.spendcairn.ui.expense

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// How the expense screens write a day, and give it to Material's date pickers. The app's words are
// English, so dates are written in English whatever the phone's language is.

/** A day of the current year, such as `21 Dec`. */
internal val DAY_AND_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/** A day with its year, such as `21 Dec 2025`. */
internal val WHOLE_DATE: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

/** The date pickers count in milliseconds from the start of 1970 in UTC. */
private const val MILLIS_PER_DAY = 86_400_000L

/**
 * A date as a date picker takes it.
 *
 * @return the start of that date in UTC, in milliseconds.
 * @throws ArithmeticException for a date hundreds of millions of years away.
 */
internal fun LocalDate.toPickerMillis(): Long = Math.multiplyExact(toEpochDay(), MILLIS_PER_DAY)

/**
 * A date as a date picker gives it.
 *
 * @param millis a moment of that date in UTC, in milliseconds.
 * @return the date.
 * @throws java.time.DateTimeException for a moment hundreds of millions of years away.
 */
internal fun dateFromPicker(millis: Long): LocalDate =
    LocalDate.ofEpochDay(Math.floorDiv(millis, MILLIS_PER_DAY))
