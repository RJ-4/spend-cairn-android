package io.github.rj_4.spendcairn.ui.analysis

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.Trend
import io.github.rj_4.spendcairn.data.madeUpTrend
import java.time.LocalDate
import java.time.YearMonth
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

/** Tests what the Trend tab asks the server for and what it then shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class TrendViewModelTest {
    private val expenses = FakeExpenseRepository()

    /** The date in India. A test moves it on. */
    private var today = LocalDate.of(2026, 12, 23)

    /** Every month that was asked for, `null` for the current one. */
    private val asked = mutableListOf<YearMonth?>()

    /** What the server answers, at the start the month that is asked for. A test replaces it. */
    private var answer: suspend (YearMonth?) -> ApiResult<Trend> =
        { ApiResult.Success(madeUpTrend().copy(month = it ?: YearMonth.from(today))) }

    /** Runs the ViewModel's coroutines on test time, and records the requests. Throws no exceptions. */
    @Before
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
        expenses.onTrend = { month ->
            asked += month
            answer(month)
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
    private fun TestScope.open(): TrendViewModel {
        val viewModel = TrendViewModel(expenses) { today }
        advanceUntilIdle()
        return viewModel
    }

    /**
     * The tab first asks for the current month.
     *
     * @throws AssertionError if it asks for or shows something else.
     */
    @Test
    fun `ANA-2 it opens on the current month`() = runTest {
        val viewModel = open()

        assertEquals(listOf<YearMonth?>(null), asked)
        assertEquals(YearMonth.of(2026, 12), viewModel.state.value.shownMonth)
        assertEquals(TrendContent.Loaded(madeUpTrend()), viewModel.state.value.content)
    }

    /**
     * An earlier month is asked for by name, and the current one again as "current".
     *
     * @throws AssertionError if another month is asked for or the panel stays.
     */
    @Test
    fun `ANA-2 a chosen month is asked for`() = runTest {
        val viewModel = open()
        val march = YearMonth.of(2025, 3)

        viewModel.openMonths()
        assertEquals(true, viewModel.state.value.choosing)
        viewModel.choose(march)
        advanceUntilIdle()
        assertEquals(false, viewModel.state.value.choosing)
        assertEquals(march, viewModel.state.value.shownMonth)
        viewModel.choose(YearMonth.of(2026, 12))
        advanceUntilIdle()

        assertEquals(listOf(null, march, null), asked)
    }

    /**
     * Closing the panel asks for nothing.
     *
     * @throws AssertionError if the month changes or a request is made.
     */
    @Test
    fun `ANA-2 closing the panel keeps the month`() = runTest {
        val viewModel = open()

        viewModel.openMonths()
        viewModel.closeMonths()
        advanceUntilIdle()

        assertEquals(false, viewModel.state.value.choosing)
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
        assertEquals(TrendContent.Failed(ApiFailure.NoConnection), viewModel.state.value.content)

        answer = { ApiResult.Success(madeUpTrend()) }
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(TrendContent.Loaded(madeUpTrend()), viewModel.state.value.content)
    }

    /**
     * A change of an expense loads the same month again.
     *
     * @throws AssertionError if nothing or another month is asked for.
     */
    @Test
    fun `EXP-9 a change of an expense loads again`() = runTest {
        val viewModel = open()
        val march = YearMonth.of(2025, 3)
        viewModel.choose(march)
        advanceUntilIdle()

        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(listOf(null, march, march), asked)
    }

    /**
     * The screen that comes back on the same day asks nothing. In a new month, the tab that shows
     * the current month moves on with it.
     *
     * @throws AssertionError if it does the other.
     */
    @Test
    fun `ANA-2 the current month moves on with a new day`() = runTest {
        val viewModel = open()

        viewModel.checkDate()
        advanceUntilIdle()
        assertEquals(1, asked.size)
        today = LocalDate.of(2027, 1, 1)
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(listOf<YearMonth?>(null, null), asked)
        assertEquals(YearMonth.of(2027, 1), viewModel.state.value.shownMonth)
    }

    /**
     * The tab is about the month that the server answered for, also when the phone's date says
     * that the current month is another one.
     *
     * @throws AssertionError if the phone's month shows.
     */
    @Test
    fun `ANA-2 the server says which month is the current one`() = runTest {
        today = LocalDate.of(2027, 1, 1)
        answer = { ApiResult.Success(madeUpTrend()) }

        val viewModel = open()

        assertEquals(YearMonth.of(2026, 12), viewModel.state.value.shownMonth)
    }

    /**
     * When the server is already in a later month than the phone, the phone's month is a past one
     * that can be chosen, and the server's month stays "current".
     *
     * @throws AssertionError if the phone's month cannot be asked for.
     */
    @Test
    fun `ANA-2 a server ahead of the phone decides which months are past`() = runTest {
        today = LocalDate.of(2026, 11, 30)
        answer = { ApiResult.Success(madeUpTrend().copy(month = it ?: YearMonth.of(2026, 12))) }
        val viewModel = open()
        assertEquals(YearMonth.of(2026, 12), viewModel.state.value.latestMonth)

        viewModel.choose(YearMonth.of(2026, 11))
        advanceUntilIdle()
        viewModel.choose(YearMonth.of(2026, 12))
        advanceUntilIdle()

        assertEquals(listOf(null, YearMonth.of(2026, 11), null), asked)
    }

    /**
     * For the current month the server's last day is the day that it runs to, and for another
     * month the phone's date.
     *
     * @throws AssertionError if the other date is used.
     */
    @Test
    fun `ANA-2 the current month runs to the server's day`() = runTest {
        today = LocalDate.of(2027, 1, 1)
        answer = { ApiResult.Success(madeUpTrend().copy(month = it ?: YearMonth.of(2026, 12))) }
        val viewModel = open()
        assertEquals(LocalDate.of(2026, 12, 23), viewModel.state.value.runningDate)

        viewModel.choose(YearMonth.of(2025, 3))
        advanceUntilIdle()

        assertEquals(today, viewModel.state.value.runningDate)
    }

    /**
     * The late answer for the month before does not replace the answer for the new one.
     *
     * @throws AssertionError if it does.
     */
    @Test
    fun `ANA-2 a late answer for an old month is ignored`() = runTest {
        val first = CompletableDeferred<ApiResult<Trend>>()
        answer = { first.await() }
        val viewModel = open()

        val newer = madeUpTrend().copy(days = emptyList())
        answer = { ApiResult.Success(newer) }
        viewModel.choose(YearMonth.of(2025, 3))
        advanceUntilIdle()
        first.complete(ApiResult.Success(madeUpTrend()))
        advanceUntilIdle()

        assertEquals(TrendContent.Loaded(newer), viewModel.state.value.content)
    }
}
