package io.github.rj_4.spendcairn.ui.analysis

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the view that the tabs of the Analysis screen share. */
class AnalysisViewModelTest {
    /**
     * It starts on "My expenses", and a chosen view closes the panel.
     *
     * @throws AssertionError if the view or the panel is wrong.
     */
    @Test
    fun `ANA-6 my expenses is the default and the view can be switched`() {
        val viewModel = AnalysisViewModel()
        assertEquals(AnalysisState(AnalysisView.MY_EXPENSES), viewModel.state.value)

        viewModel.openViews()
        assertEquals(true, viewModel.state.value.choosingView)
        viewModel.show(AnalysisView.TOTAL_PAID)

        assertEquals(AnalysisState(AnalysisView.TOTAL_PAID), viewModel.state.value)
    }

    /**
     * Closing the panel keeps the view.
     *
     * @throws AssertionError if the view changes.
     */
    @Test
    fun `ANA-6 closing the panel keeps the view`() {
        val viewModel = AnalysisViewModel()

        viewModel.openViews()
        viewModel.closeViews()

        assertEquals(AnalysisState(), viewModel.state.value)
    }
}
