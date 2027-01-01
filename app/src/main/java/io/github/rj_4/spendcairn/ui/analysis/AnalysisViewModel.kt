package io.github.rj_4.spendcairn.ui.analysis

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Key of the chosen tab in the saved state. */
private const val TAB_KEY = "analysisTab"

/**
 * Holds what the tabs of the Analysis screen share: the chosen tab and the view, "My expenses" at
 * the start (ANA-6). Each tab holds its own period and answer in its own ViewModel.
 *
 * @property drafts saved state that logout empties. It keeps the chosen tab when Android ends the
 *   process.
 */
class AnalysisViewModel(private val drafts: SavedStateHandle) : ViewModel() {
    private val mutableState =
        MutableStateFlow(AnalysisState(drafts[TAB_KEY] ?: AnalysisTab.BREAKDOWN))

    /** What the screen shows around its tabs. */
    val state: StateFlow<AnalysisState> = mutableState.asStateFlow()

    /**
     * Shows another tab.
     *
     * Throws no exceptions.
     *
     * @param tab the tab.
     */
    fun select(tab: AnalysisTab) {
        drafts[TAB_KEY] = tab
        mutableState.update { it.copy(tab = tab) }
    }

    /**
     * Opens the panel of views.
     *
     * Throws no exceptions.
     */
    fun openViews() = mutableState.update { it.copy(choosingView = true) }

    /**
     * Closes the panel of views and leaves the view as it was.
     *
     * Throws no exceptions.
     */
    fun closeViews() = mutableState.update { it.copy(choosingView = false) }

    /**
     * Shows another view, and closes the panel. Nothing is asked for: the answers have both.
     *
     * Throws no exceptions.
     *
     * @param view the view to show.
     */
    fun show(view: AnalysisView) =
        mutableState.update { it.copy(view = view, choosingView = false) }
}
