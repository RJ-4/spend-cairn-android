package io.github.rj_4.spendcairn.ui.analysis

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Comparison
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.madeUpComparison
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

private val DECEMBER = YearMonth.of(2026, 12)
private val NOVEMBER = YearMonth.of(2026, 11)
private val LAST_DECEMBER = YearMonth.of(2025, 12)

/** Tests what the Compare tab asks the server for and what it then shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class CompareViewModelTest {
    private val expenses = FakeExpenseRepository()

    /** The date in India. A test moves it on. */
    private var today = LocalDate.of(2026, 12, 23)

    /** Every month and other month that was asked for, `null` for the server's default. */
    private val asked = mutableListOf<Pair<YearMonth?, YearMonth?>>()

    /** What the server answers, at the start what is asked for. A test replaces it. */
    private var answer: suspend (YearMonth?, YearMonth?) -> ApiResult<Comparison> = { month, with ->
        val shown = month ?: YearMonth.from(today)
        ApiResult.Success(
            madeUpComparison().copy(month = shown, with = with ?: shown.minusMonths(1)),
        )
    }

    /** Runs the ViewModel's coroutines on test time, and records the requests. Throws no exceptions. */
    @Before
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
        expenses.onComparison = { month, with ->
            asked += month to with
            answer(month, with)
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
    private fun TestScope.open(): CompareViewModel {
        val viewModel = CompareViewModel(expenses) { today }
        advanceUntilIdle()
        return viewModel
    }

    /**
     * The tab first asks for the current month with the month before, which the server picks.
     *
     * @throws AssertionError if it asks for or shows something else.
     */
    @Test
    fun `ANA-3 it opens on the current month and the one before`() = runTest {
        val viewModel = open()

        assertEquals(listOf<Pair<YearMonth?, YearMonth?>>(null to null), asked)
        assertEquals(DECEMBER, viewModel.state.value.shownMonth)
        assertEquals(NOVEMBER, viewModel.state.value.shownWith)
        assertEquals(listOf(NOVEMBER, LAST_DECEMBER), viewModel.state.value.choices)
    }

    /**
     * An earlier year is sent with its month, and the month before again without either.
     *
     * @throws AssertionError if a request or a choice is wrong.
     */
    @Test
    fun `ANA-3 an earlier year can be chosen and left`() = runTest {
        val viewModel = open()

        viewModel.openWith()
        assertEquals(CompareChoosing.WITH, viewModel.state.value.choosing)
        viewModel.compareWith(LAST_DECEMBER)
        advanceUntilIdle()
        assertEquals(CompareChoosing.NOTHING, viewModel.state.value.choosing)
        assertEquals(LAST_DECEMBER, viewModel.state.value.shownWith)
        assertEquals(listOf(NOVEMBER, LAST_DECEMBER), viewModel.state.value.choices)
        viewModel.compareWith(NOVEMBER)
        advanceUntilIdle()

        assertEquals(listOf(null to null, DECEMBER to LAST_DECEMBER, null to null), asked)
    }

    /**
     * A new month is compared with the month before it, not with the year that was chosen for the
     * old one.
     *
     * @throws AssertionError if the old choice is sent.
     */
    @Test
    fun `ANA-3 another month starts with the month before it`() = runTest {
        val viewModel = open()
        viewModel.compareWith(LAST_DECEMBER)
        advanceUntilIdle()

        val march = YearMonth.of(2025, 3)
        viewModel.openMonths()
        assertEquals(CompareChoosing.MONTH, viewModel.state.value.choosing)
        viewModel.choose(march)
        advanceUntilIdle()

        assertEquals(march to null, asked.last())
        assertEquals(YearMonth.of(2025, 2), viewModel.state.value.shownWith)
        viewModel.choose(DECEMBER)
        advanceUntilIdle()
        assertEquals(null to null, asked.last())
    }

    /**
     * When the phone is still in the month before the server's, the phone's month is asked for by
     * name, and the server's latest one as "current".
     *
     * @throws AssertionError if the other is asked for.
     */
    @Test
    fun `ANA-3 the server says which month is the current one`() = runTest {
        today = LocalDate.of(2026, 11, 30)
        answer = { month, _ ->
            ApiResult.Success(madeUpComparison().copy(month = month ?: DECEMBER))
        }
        val viewModel = open()
        assertEquals(DECEMBER, viewModel.state.value.latestMonth)

        viewModel.choose(DECEMBER)
        advanceUntilIdle()
        assertEquals(null to null, asked.last())
        viewModel.choose(NOVEMBER)
        advanceUntilIdle()
        assertEquals(NOVEMBER to null, asked.last())
    }

    /**
     * For January 1900, whose month before the server refuses, the default is never sent, also
     * when the user taps it.
     *
     * @throws AssertionError if 1899-12 is sent.
     */
    @Test
    fun `ANA-5 the month before the first one is never sent`() = runTest {
        val viewModel = open()
        val first = YearMonth.of(1900, 1)
        viewModel.choose(first)
        advanceUntilIdle()

        viewModel.compareWith(viewModel.state.value.shownWith)
        advanceUntilIdle()

        assertEquals(first to null, asked.last())
    }

    /**
     * Closing a panel asks for nothing.
     *
     * @throws AssertionError if a request is made.
     */
    @Test
    fun `ANA-3 closing a panel keeps the choice`() = runTest {
        val viewModel = open()

        viewModel.openWith()
        viewModel.closeChoosing()
        advanceUntilIdle()

        assertEquals(CompareChoosing.NOTHING, viewModel.state.value.choosing)
        assertEquals(1, asked.size)
    }

    /**
     * A failed load says so, keeps the choice, and Retry asks the same again.
     *
     * @throws AssertionError if the choice is lost.
     */
    @Test
    fun `APP-3 a failed load can be tried again`() = runTest {
        val viewModel = open()
        answer = { _, _ -> ApiResult.Failure(ApiFailure.NoConnection) }
        viewModel.compareWith(LAST_DECEMBER)
        advanceUntilIdle()
        assertEquals(CompareContent.Failed(ApiFailure.NoConnection), viewModel.state.value.content)
        assertEquals(LAST_DECEMBER, viewModel.state.value.shownWith)
        assertEquals(listOf(NOVEMBER, LAST_DECEMBER), viewModel.state.value.choices)

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(DECEMBER to LAST_DECEMBER, asked.last())
        assertEquals(3, asked.size)
    }

    /**
     * A change of an expense loads the same months again.
     *
     * @throws AssertionError if nothing or something else is asked for.
     */
    @Test
    fun `EXP-9 a change of an expense loads again`() = runTest {
        val viewModel = open()
        viewModel.compareWith(LAST_DECEMBER)
        advanceUntilIdle()

        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(DECEMBER to LAST_DECEMBER, asked.last())
        assertEquals(3, asked.size)
    }

    /**
     * The same day asks nothing, and another day of the month keeps the chosen year. In a new
     * month, the current month moves on and is compared with the month before again.
     *
     * @throws AssertionError if it does something else.
     */
    @Test
    fun `ANA-4 the current month moves on with a new day`() = runTest {
        today = LocalDate.of(2026, 12, 22)
        val viewModel = open()
        viewModel.compareWith(LAST_DECEMBER)
        advanceUntilIdle()

        viewModel.checkDate()
        advanceUntilIdle()
        assertEquals(2, asked.size)
        today = LocalDate.of(2026, 12, 23)
        viewModel.checkDate()
        advanceUntilIdle()
        assertEquals(DECEMBER to LAST_DECEMBER, asked.last())
        today = LocalDate.of(2027, 1, 1)
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(null to null, asked.last())
        assertEquals(YearMonth.of(2027, 1), viewModel.state.value.shownMonth)
    }

    /**
     * A change of an expense in a new month moves on as coming back does.
     *
     * @throws AssertionError if the old month or its year is asked for.
     */
    @Test
    fun `ANA-3 a change in a new month drops the chosen year`() = runTest {
        val viewModel = openWithLastDecember()

        today = LocalDate.of(2027, 1, 1)
        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(null to null, asked.last())
        assertEquals(YearMonth.of(2027, 1), viewModel.state.value.shownMonth)
    }

    /**
     * So does Retry.
     *
     * @throws AssertionError if the old month or its year is asked for.
     */
    @Test
    fun `ANA-3 a retry in a new month drops the chosen year`() = runTest {
        val viewModel = openWithLastDecember()

        today = LocalDate.of(2027, 1, 1)
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(null to null, asked.last())
        assertEquals(YearMonth.of(2027, 1), viewModel.state.value.shownMonth)
    }

    /**
     * A choice made on a screen that still shows the old month is about that month, which from
     * then on is asked for by name.
     *
     * @throws AssertionError if another month is asked for or shown.
     */
    @Test
    fun `ANA-3 a choice after a new month started keeps the shown month`() = runTest {
        val viewModel = openWithLastDecember()

        today = LocalDate.of(2027, 1, 1)
        viewModel.compareWith(NOVEMBER)
        advanceUntilIdle()
        assertEquals(DECEMBER to null, asked.last())
        assertEquals(DECEMBER, viewModel.state.value.shownMonth)

        viewModel.compareWith(LAST_DECEMBER)
        advanceUntilIdle()
        assertEquals(DECEMBER to LAST_DECEMBER, asked.last())
    }

    /**
     * Opens the tab on 31 December and compares the current month with December 2025.
     *
     * Throws no exceptions.
     *
     * @return the ViewModel.
     */
    private fun TestScope.openWithLastDecember(): CompareViewModel {
        today = LocalDate.of(2026, 12, 31)
        val viewModel = open()
        viewModel.compareWith(LAST_DECEMBER)
        advanceUntilIdle()
        return viewModel
    }

    /**
     * An earlier month that was chosen stays, also with its earlier year, in a new month.
     *
     * @throws AssertionError if either is forgotten.
     */
    @Test
    fun `ANA-3 a chosen month stays in a new month`() = runTest {
        val viewModel = open()
        val march = YearMonth.of(2026, 3)
        viewModel.choose(march)
        advanceUntilIdle()
        viewModel.compareWith(YearMonth.of(2025, 3))
        advanceUntilIdle()

        today = LocalDate.of(2027, 1, 1)
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(march to YearMonth.of(2025, 3), asked.last())
    }

    /**
     * The late answer for the months before does not replace the answer for the new ones.
     *
     * @throws AssertionError if it does.
     */
    @Test
    fun `ANA-3 a late answer for old months is ignored`() = runTest {
        val first = CompletableDeferred<ApiResult<Comparison>>()
        answer = { _, _ -> first.await() }
        val viewModel = open()

        val newer = madeUpComparison().copy(hasEarlierData = false)
        answer = { _, _ -> ApiResult.Success(newer) }
        viewModel.choose(YearMonth.of(2025, 3))
        advanceUntilIdle()
        first.complete(ApiResult.Success(madeUpComparison()))
        advanceUntilIdle()

        assertEquals(CompareContent.Loaded(newer), viewModel.state.value.content)
    }
}
