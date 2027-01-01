package io.github.rj_4.spendcairn.ui.analysis

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Trend
import java.time.LocalDate
import java.time.YearMonth

/**
 * What the Trend tab shows.
 *
 * @property today the date in India when the trend was last asked for.
 * @property month the chosen month, or `null` for the current one, which moves on with the date.
 * @property content what the server answered for [month].
 * @property choosing whether the panel of months is open.
 */
data class TrendState(
    val today: LocalDate,
    val month: YearMonth? = null,
    val content: TrendContent = TrendContent.Loading,
    val choosing: Boolean = false,
) {
    /**
     * The month that the tab is about: the server's once it answered, because the server says
     * which month is the current one, and until then the chosen one or the phone's.
     */
    val shownMonth: YearMonth
        get() = (content as? TrendContent.Loaded)?.trend?.month ?: month ?: YearMonth.from(today)

    /**
     * The last month that can be chosen: the phone's current month, or the shown one if the server
     * is already in a later month.
     */
    val latestMonth: YearMonth
        get() = maxOf(YearMonth.from(today), shownMonth)

    /**
     * The day that the month that is not over runs to: the server's last day when the current
     * month was asked for, because the server says which day it is, and else the phone's.
     */
    val runningDate: LocalDate
        get() = (content as? TrendContent.Loaded)?.trend?.to?.takeIf { month == null } ?: today
}

/** The trend, or why there is none to show yet. */
sealed interface TrendContent {
    /** Waiting for the answer. */
    data object Loading : TrendContent

    /**
     * The answer did not arrive.
     *
     * @property failure why it did not.
     */
    data class Failed(val failure: ApiFailure) : TrendContent

    /**
     * The server's answer.
     *
     * @property trend both views of the month and of its year.
     */
    data class Loaded(val trend: Trend) : TrendContent
}
