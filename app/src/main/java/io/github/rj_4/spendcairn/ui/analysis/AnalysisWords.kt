package io.github.rj_4.spendcairn.ui.analysis

import androidx.annotation.StringRes
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.expense.WHOLE_DATE
import io.github.rj_4.spendcairn.ui.list.datesText
import java.time.LocalDate

/** The name of a view, as the app shows it. Throws no exceptions. */
@get:StringRes
internal val AnalysisView.label: Int
    get() = when (this) {
        AnalysisView.MY_EXPENSES -> R.string.list_my_expenses
        AnalysisView.TOTAL_PAID -> R.string.list_total_paid
    }

/** The name of a tab, as the app shows it. Throws no exceptions. */
@get:StringRes
internal val AnalysisTab.label: Int
    get() = when (this) {
        AnalysisTab.BREAKDOWN -> R.string.analysis_breakdown
        AnalysisTab.TREND -> R.string.analysis_trend
        AnalysisTab.COMPARE -> R.string.analysis_compare
    }

/**
 * The days of a report's period, as the design writes them: the month once for days of one month.
 *
 * Throws no exceptions.
 *
 * @param from first day, as the server says.
 * @param to last day, not before [from].
 * @return such as `1-23 Dec 2026`, `1 Apr - 23 Dec 2026` or `23 Dec 2026`.
 */
internal fun spanText(from: LocalDate, to: LocalDate): String =
    if (from != to && from.year == to.year && from.month == to.month) {
        "${from.dayOfMonth}-${WHOLE_DATE.format(to)}"
    } else {
        datesText(from, to)
    }

/**
 * How long a category's bar is drawn, as a part of the whole line. It is a ratio for a drawing,
 * and never an amount, so floating point is fine.
 *
 * Throws no exceptions.
 *
 * @param percentage the server's percentage, such as `37.3`.
 * @return from 0 to 1, and 0 for a text that is no number.
 */
internal fun barPart(percentage: String): Float =
    ((percentage.toFloatOrNull() ?: 0f) / 100f).coerceIn(0f, 1f)
