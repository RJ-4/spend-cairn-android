package io.github.rj_4.spendcairn.ui.analysis

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Breakdown
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.ReportPeriod
import io.github.rj_4.spendcairn.data.madeUpBreakdown
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Tests what the Breakdown tab asks the server for and what it then shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class BreakdownViewModelTest {
    private val expenses = FakeExpenseRepository()

    /** The date in India. A test moves it on. */
    private var today = LocalDate.of(2026, 12, 23)

    /** Every period that was asked for. */
    private val asked = mutableListOf<ReportPeriod>()

    /** What the server answers. A test replaces it. */
    private var answer: suspend (ReportPeriod) -> ApiResult<Breakdown> =
        { ApiResult.Success(madeUpBreakdown()) }

    /** Runs the ViewModel's coroutines on test time, and records the requests. Throws no exceptions. */
    @Before
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
        expenses.onBreakdown = { period ->
            asked += period
            answer(period)
        }
    }

    /** Restores the main dispatcher. Throws no exceptions. */
    @After
    fun resetMain() = Dispatchers.resetMain()

    /**
     * Creates the ViewModel, as showing the tab does, and lets it finish.
     *
     * Throws no exceptions.
     *
     * @return the ViewModel.
     */
    private fun TestScope.open(): BreakdownViewModel {
        val viewModel = BreakdownViewModel(expenses) { today }
        advanceUntilIdle()
        return viewModel
    }

    /**
     * The tab first asks for the current month.
     *
     * @throws AssertionError if it asks for or shows something else.
     */
    @Test
    fun `ANA-1 it opens on the current month`() = runTest {
        val viewModel = open()

        assertEquals(listOf(ReportPeriod()), asked)
        assertEquals(BreakdownContent.Loaded(madeUpBreakdown()), viewModel.state.value.content)
    }

    /**
     * A chosen period and chosen dates are asked for, and the panels close.
     *
     * @throws AssertionError if another period is asked for or a panel stays.
     */
    @Test
    fun `ANA-1 a chosen period and custom dates are asked for`() = runTest {
        val viewModel = open()

        viewModel.openPeriods()
        assertEquals(BreakdownChoosing.PERIOD, viewModel.state.value.choosing)
        viewModel.choose(ReportPeriod(ListPeriod.LAST_YEAR))
        advanceUntilIdle()
        assertEquals(BreakdownChoosing.NOTHING, viewModel.state.value.choosing)
        viewModel.openDates()
        assertEquals(BreakdownChoosing.DATES, viewModel.state.value.choosing)
        val from = LocalDate.of(2026, 4, 1)
        viewModel.chooseDates(from, today)
        advanceUntilIdle()

        val custom = ReportPeriod(ListPeriod.CUSTOM, from, today)
        assertEquals(listOf(ReportPeriod(), ReportPeriod(ListPeriod.LAST_YEAR), custom), asked)
        assertEquals(BreakdownChoosing.NOTHING, viewModel.state.value.choosing)
    }

    /**
     * Closing the panel asks for nothing.
     *
     * @throws AssertionError if the period changes or a request is made.
     */
    @Test
    fun `ANA-1 closing the panel keeps the period`() = runTest {
        val viewModel = open()

        viewModel.openPeriods()
        viewModel.closeChoosing()
        advanceUntilIdle()

        assertEquals(BreakdownChoosing.NOTHING, viewModel.state.value.choosing)
        assertEquals(1, asked.size)
    }

    /**
     * A load that failed is shown as such, and Retry asks again.
     *
     * @throws AssertionError if the failure is hidden or Retry asks nothing.
     */
    @Test
    fun `APP-3 a failed load can be tried again`() = runTest {
        answer = { ApiResult.Failure(ApiFailure.NoConnection) }
        val viewModel = open()
        assertEquals(
            BreakdownContent.Failed(ApiFailure.NoConnection),
            viewModel.state.value.content,
        )

        answer = { ApiResult.Success(madeUpBreakdown()) }
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(BreakdownContent.Loaded(madeUpBreakdown()), viewModel.state.value.content)
    }

    /**
     * A change of an expense loads again.
     *
     * @throws AssertionError if nothing is asked.
     */
    @Test
    fun `EXP-9 a change of an expense loads again`() = runTest {
        open()

        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(2, asked.size)
    }

    /**
     * The screen that comes back on the same day asks nothing, and on a new day loads again.
     *
     * @throws AssertionError if it does the other.
     */
    @Test
    fun `ANA-1 it loads again only on a new day`() = runTest {
        val viewModel = open()

        viewModel.checkDate()
        advanceUntilIdle()
        assertEquals(1, asked.size)
        today = today.plusDays(1)
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(2, asked.size)
        assertEquals(today, viewModel.state.value.today)
    }

    /**
     * The late answer for the period before does not replace the answer for the new one.
     *
     * @throws AssertionError if it does.
     */
    @Test
    fun `ANA-1 a late answer for an old period is ignored`() = runTest {
        val first = CompletableDeferred<ApiResult<Breakdown>>()
        answer = { first.await() }
        val viewModel = open()

        val newer = madeUpBreakdown().copy(hasExpenses = false)
        answer = { ApiResult.Success(newer) }
        viewModel.choose(ReportPeriod(ListPeriod.PREVIOUS_MONTH))
        advanceUntilIdle()
        first.complete(ApiResult.Success(madeUpBreakdown()))
        advanceUntilIdle()

        assertEquals(BreakdownContent.Loaded(newer), viewModel.state.value.content)
    }
}
