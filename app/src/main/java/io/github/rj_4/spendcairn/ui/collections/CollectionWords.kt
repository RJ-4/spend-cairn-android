package io.github.rj_4.spendcairn.ui.collections

import io.github.rj_4.spendcairn.ui.expense.DAY_AND_MONTH
import io.github.rj_4.spendcairn.ui.expense.WHOLE_DATE
import io.github.rj_4.spendcairn.ui.expense.PeriodChoice
import java.time.LocalDate

/**
 * The days of a collection's expenses, as its row writes them. The year is left out where it is the
 * usual one, which is that of the row's section, or the current one.
 *
 * Throws no exceptions.
 *
 * @param first day of the oldest expense.
 * @param last day of the latest one, not before [first].
 * @param usualYear the year that is not written.
 * @return such as `12 Oct - 23 Nov`, `3 - 28 Nov 2025`, `12 Dec 2025 - 19 Aug` or `3 Nov`.
 */
internal fun collectionDates(first: LocalDate, last: LocalDate, usualYear: Int): String {
    val end = (if (last.year == usualYear) DAY_AND_MONTH else WHOLE_DATE).format(last)
    return when {
        first == last -> end
        first.year == last.year && first.month == last.month -> "${first.dayOfMonth} - $end"
        first.year == last.year -> "${DAY_AND_MONTH.format(first)} - $end"
        else -> "${(if (first.year == usualYear) DAY_AND_MONTH else WHOLE_DATE).format(first)} - $end"
    }
}

/**
 * The years that the panel of periods offers: those with an expense in a collection, as the server
 * says, and the one that is shown. Without any, the current one.
 *
 * Throws no exceptions.
 *
 * @param expenseYears the server's years.
 * @param shown the shown period.
 * @param today the current date in India.
 * @return the years, oldest first.
 */
internal fun offeredYears(
    expenseYears: List<Int>,
    shown: PeriodChoice,
    today: LocalDate,
): List<Int> = (expenseYears + listOfNotNull((shown as? PeriodChoice.Year)?.year))
    .ifEmpty { listOf(today.year) }
    .distinct()
    .sorted()
