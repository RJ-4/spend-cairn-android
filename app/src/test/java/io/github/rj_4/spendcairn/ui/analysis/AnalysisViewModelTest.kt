package io.github.rj_4.spendcairn.ui.analysis

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the tab and the view that the tabs of the Analysis screen share. */
class AnalysisViewModelTest {
    /**
     * It starts on "My expenses", and a chosen view closes the panel.
     *
     * @throws AssertionError if the view or the panel is wrong.
     */
    @Test
    fun `ANA-6 my expenses is the default and the view can be switched`() {
        val viewModel = AnalysisViewModel(SavedStateHandle())
        assertEquals(AnalysisState(view = AnalysisView.MY_EXPENSES), viewModel.state.value)

        viewModel.openViews()
        assertEquals(true, viewModel.state.value.choosingView)
        viewModel.show(AnalysisView.TOTAL_PAID)

        assertEquals(AnalysisState(view = AnalysisView.TOTAL_PAID), viewModel.state.value)
    }

    /**
     * Closing the panel keeps the view.
     *
     * @throws AssertionError if the view changes.
     */
    @Test
    fun `ANA-6 closing the panel keeps the view`() {
        val viewModel = AnalysisViewModel(SavedStateHandle())

        viewModel.openViews()
        viewModel.closeViews()

        assertEquals(AnalysisState(), viewModel.state.value)
    }

    /**
     * The chosen tab is there again after Android ended the process, and the view is kept while
     * tabs change.
     *
     * @throws AssertionError if the tab is forgotten or the view changes.
     */
    @Test
    fun `ANA-2 the chosen tab survives the end of the process`() {
        val drafts = SavedStateHandle()
        val viewModel = AnalysisViewModel(drafts)
        assertEquals(AnalysisTab.BREAKDOWN, viewModel.state.value.tab)
        viewModel.show(AnalysisView.TOTAL_PAID)

        viewModel.select(AnalysisTab.TREND)

        assertEquals(
            AnalysisState(AnalysisTab.TREND, AnalysisView.TOTAL_PAID),
            viewModel.state.value,
        )
        val restored = SavedStateHandle(drafts.keys().associateWith { drafts.get<Any>(it) })
        assertEquals(AnalysisTab.TREND, AnalysisViewModel(restored).state.value.tab)
    }
}
