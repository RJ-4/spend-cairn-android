package io.github.rj_4.spendcairn.ui.analysis

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Breakdown
import io.github.rj_4.spendcairn.data.ReportPeriod
import java.time.LocalDate

/** What is open for choosing the period of the breakdown. */
enum class BreakdownChoosing {
    NOTHING,

    /** The panel of periods. */
    PERIOD,

    /** The date range picker of a custom period. */
    DATES,
}

/**
 * What the Breakdown tab shows.
 *
 * @property today the date in India when the breakdown was last asked for.
 * @property period which period it shows.
 * @property content what the server answered for [period].
 * @property choosing what is open for choosing another period.
 */
data class BreakdownState(
    val today: LocalDate,
    val period: ReportPeriod = ReportPeriod(),
    val content: BreakdownContent = BreakdownContent.Loading,
    val choosing: BreakdownChoosing = BreakdownChoosing.NOTHING,
)

/** The breakdown, or why there is none to show yet. */
sealed interface BreakdownContent {
    /** Waiting for the answer. */
    data object Loading : BreakdownContent

    /**
     * The answer did not arrive.
     *
     * @property failure why it did not.
     */
    data class Failed(val failure: ApiFailure) : BreakdownContent

    /**
     * The server's answer.
     *
     * @property breakdown both views of the period.
     */
    data class Loaded(val breakdown: Breakdown) : BreakdownContent
}
