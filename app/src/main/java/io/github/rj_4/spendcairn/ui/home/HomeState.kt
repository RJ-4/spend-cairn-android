package io.github.rj_4.spendcairn.ui.home

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Summary
import io.github.rj_4.spendcairn.data.SummaryFilter
import java.time.LocalDate

/** Which of the two views the home screen shows (HOME-3). */
enum class HomeView {
    MY_EXPENSES,
    TOTAL_PAID,
}

/** What is open for choosing a period (HOME-1). */
enum class Choosing {
    NOTHING,

    /** The panel of periods. */
    PERIOD,

    /** The date range picker of a custom period. */
    DATES,
}

/**
 * What the home screen shows.
 *
 * @property today the date in India when the summary was last asked for.
 * @property filter which period it shows.
 * @property view which total is the main number, and which categories are the stones (HOME-3).
 * @property content what the server answered for [filter].
 * @property choosing what is open for choosing another period.
 */
data class HomeState(
    val today: LocalDate,
    val filter: SummaryFilter = SummaryFilter(),
    val view: HomeView = HomeView.MY_EXPENSES,
    val content: HomeContent = HomeContent.Loading,
    val choosing: Choosing = Choosing.NOTHING,
)

/** The summary of the home screen, or why there is none to show yet. */
sealed interface HomeContent {
    /** Waiting for the answer. */
    data object Loading : HomeContent

    /**
     * The answer did not arrive.
     *
     * @property failure why it did not.
     */
    data class Failed(val failure: ApiFailure) : HomeContent

    /**
     * The server's answer.
     *
     * @property summary the period's totals and categories.
     */
    data class Loaded(val summary: Summary) : HomeContent
}
