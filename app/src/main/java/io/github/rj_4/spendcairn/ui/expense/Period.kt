package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.list.datesText
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// The periods that Home, the expense list and Collections choose from (HOME-1, LIST-1, COL-5).

/** How many years the Year list of Home and the expense list shows. */
private const val RECENT_YEARS = 10

// The app's words are English, so dates are written in English whatever the phone's language is.

/** A month with its year, such as `December 2026`. */
internal val LONG_MONTH_AND_YEAR: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/**
 * The kinds of period, in the order the panel shows them. A screen says which of them it offers.
 *
 * @property hasArrows whether there is a period of the same kind before this one.
 */
internal enum class PeriodKind(val hasArrows: Boolean = false) {
    MONTH(hasArrows = true),
    YEAR(hasArrows = true),
    CUSTOM,
    ALL_TIME,
}

/** A period as the user chose it in the panel. */
internal sealed interface PeriodChoice {
    /** The kind of period. */
    val kind: PeriodKind

    /**
     * A calendar month.
     *
     * @property month the month.
     */
    data class Month(val month: YearMonth) : PeriodChoice {
        override val kind = PeriodKind.MONTH
    }

    /**
     * A calendar year.
     *
     * @property year the year.
     */
    data class Year(val year: Int) : PeriodChoice {
        override val kind = PeriodKind.YEAR
    }

    /**
     * Two chosen days, both included.
     *
     * @property from first day.
     * @property to last day, not before [from].
     */
    data class Custom(val from: LocalDate, val to: LocalDate) : PeriodChoice {
        override val kind = PeriodKind.CUSTOM
    }

    /** Every expense up to today. */
    data object AllTime : PeriodChoice {
        override val kind = PeriodKind.ALL_TIME
    }
}

/**
 * The period that a screen shows, as the panel marks it. The server counts `back` from today.
 *
 * @param kind the kind of period.
 * @param back how many months or years before the current one.
 * @param from first day of a custom period.
 * @param to last day of a custom period.
 * @param today the current date in India.
 * @return the choice.
 * @throws NullPointerException for a custom period without both days.
 * @throws java.time.DateTimeException if [back] reaches beyond the years that Java knows.
 */
internal fun periodChoice(
    kind: PeriodKind,
    back: Int,
    from: LocalDate?,
    to: LocalDate?,
    today: LocalDate,
): PeriodChoice = when (kind) {
    PeriodKind.MONTH -> PeriodChoice.Month(YearMonth.from(today).minusMonths(back.toLong()))
    PeriodKind.YEAR -> PeriodChoice.Year(today.year - back)
    PeriodKind.CUSTOM -> PeriodChoice.Custom(from!!, to!!)
    PeriodKind.ALL_TIME -> PeriodChoice.AllTime
}

/**
 * How many months or years before the current one a choice is, as the server counts.
 *
 * Throws no exceptions.
 *
 * @param today the current date in India.
 * @return 0 for the current one, for custom dates and for all time.
 */
internal fun PeriodChoice.back(today: LocalDate): Int = when (this) {
    is PeriodChoice.Month ->
        ChronoUnit.MONTHS.between(month, YearMonth.from(today)).toInt().coerceAtLeast(0)
    is PeriodChoice.Year -> (today.year - year).coerceAtLeast(0)
    is PeriodChoice.Custom, PeriodChoice.AllTime -> 0
}

/**
 * What `back` must be on a later day, so that a month or year that was chosen stays the same one.
 * The server counts `back` from its today. The current month or year, which is 0, stays the current
 * one.
 *
 * Throws no exceptions.
 *
 * @param kind the kind of period.
 * @param back how many months or years before the one of [counted].
 * @param counted the day that [back] was counted from.
 * @param today the current date in India.
 * @return how many months or years before the one of [today].
 */
internal fun backOn(kind: PeriodKind, back: Int, counted: LocalDate, today: LocalDate): Int {
    if (back == 0) return 0
    val passed = when (kind) {
        PeriodKind.MONTH ->
            ChronoUnit.MONTHS.between(YearMonth.from(counted), YearMonth.from(today)).toInt()
        PeriodKind.YEAR -> today.year - counted.year
        PeriodKind.CUSTOM, PeriodKind.ALL_TIME -> 0
    }
    // A phone clock that was set back could make it negative, which the server refuses.
    return (back + passed).coerceAtLeast(0)
}

/**
 * The years that the Year list offers when the server does not say which have expenses: the last
 * ten, and further back if the chosen period is older.
 *
 * Throws no exceptions.
 *
 * @param today the current date in India.
 * @param chosen the shown period.
 * @return the years, oldest first.
 */
internal fun recentYears(today: LocalDate, chosen: PeriodChoice): List<Int> {
    val oldest = today.year - RECENT_YEARS + 1
    val first = if (chosen is PeriodChoice.Year) minOf(oldest, chosen.year) else oldest
    return (first..today.year).toList()
}

/**
 * The days of a custom period after a tap in the calendar. The first tap chooses the first day, and
 * a second one on the same or a later day the last one. Any other tap starts again.
 *
 * Throws no exceptions.
 *
 * @param from first day chosen so far, or `null`.
 * @param to last day chosen so far, or `null`.
 * @param day the tapped day.
 * @return the first and the last day, the last `null` if it is still to be chosen.
 */
internal fun pickDay(from: LocalDate?, to: LocalDate?, day: LocalDate): Pair<LocalDate, LocalDate?> =
    if (from != null && to == null && !day.isBefore(from)) from to day else day to null

/**
 * The title of a period whose days are known.
 *
 * Throws no exceptions.
 *
 * @param kind the kind of period.
 * @param from its first day, as the server or the user says.
 * @param to its last day, not before [from].
 * @return such as `December 2026`, `2026` or `1 Apr - 23 Dec 2026`, or `null` for "All time",
 *   which is not titled by its days.
 */
internal fun periodDays(kind: PeriodKind, from: LocalDate, to: LocalDate): String? = when (kind) {
    PeriodKind.MONTH -> LONG_MONTH_AND_YEAR.format(from)
    PeriodKind.YEAR -> from.year.toString()
    PeriodKind.CUSTOM -> datesText(from, to)
    PeriodKind.ALL_TIME -> null
}

/**
 * The title of the shown period. With the days of the server's answer it says which days the
 * server took. Without them it names the choice, because the app works out no dates.
 *
 * Throws no exceptions.
 *
 * @param kind the kind of period.
 * @param back how many months or years before the current one.
 * @param from first day, from the answer or a custom choice, or `null` while it is not known.
 * @param to last day, known when [from] is.
 * @return the title.
 */
@Composable
internal fun periodTitle(kind: PeriodKind, back: Int, from: LocalDate?, to: LocalDate?): String {
    if (kind == PeriodKind.ALL_TIME) return stringResource(R.string.period_all_time)
    if (from != null && to != null) periodDays(kind, from, to)?.let { return it }
    val month = kind == PeriodKind.MONTH
    return when (back) {
        0 -> stringResource(
            if (month) R.string.period_current_month else R.string.period_current_year,
        )
        1 -> stringResource(
            if (month) R.string.period_previous_month else R.string.period_previous_year,
        )
        else -> pluralStringResource(
            if (month) R.plurals.period_months_ago else R.plurals.period_years_ago,
            back,
            back,
        )
    }
}
