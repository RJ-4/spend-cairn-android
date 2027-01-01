package io.github.rj_4.spendcairn.ui.analysis

/** Which total the Analysis screen shows (ANA-6). Its three tabs share it. */
enum class AnalysisView {
    MY_EXPENSES,
    TOTAL_PAID,
}

/** The tabs of the Analysis screen, in the order in which it shows them. */
enum class AnalysisTab {
    BREAKDOWN,
    TREND,
    COMPARE,
}

/**
 * What the Analysis screen shows around its tabs.
 *
 * @property tab which tab is shown.
 * @property view which total every tab shows.
 * @property choosingView whether the panel that chooses [view] is open.
 */
data class AnalysisState(
    val tab: AnalysisTab = AnalysisTab.BREAKDOWN,
    val view: AnalysisView = AnalysisView.MY_EXPENSES,
    val choosingView: Boolean = false,
)
