package io.github.rj_4.spendcairn.ui.analysis

/** Which total the Analysis screen shows (ANA-6). Its three tabs share it. */
enum class AnalysisView {
    MY_EXPENSES,
    TOTAL_PAID,
}

/**
 * What the Analysis screen shows around its tabs.
 *
 * @property view which total every tab shows.
 * @property choosingView whether the panel that chooses [view] is open.
 */
data class AnalysisState(
    val view: AnalysisView = AnalysisView.MY_EXPENSES,
    val choosingView: Boolean = false,
)
