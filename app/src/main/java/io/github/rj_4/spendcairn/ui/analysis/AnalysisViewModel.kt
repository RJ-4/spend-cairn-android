package io.github.rj_4.spendcairn.ui.analysis

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Holds what the tabs of the Analysis screen share: the view, "My expenses" at the start (ANA-6).
 * Each tab holds its own period and answer in its own ViewModel.
 */
class AnalysisViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(AnalysisState())

    /** What the screen shows around its tabs. */
    val state: StateFlow<AnalysisState> = mutableState.asStateFlow()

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
    fun show(view: AnalysisView) = mutableState.update { AnalysisState(view) }
}
