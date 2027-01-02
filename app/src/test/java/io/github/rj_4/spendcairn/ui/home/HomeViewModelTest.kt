package io.github.rj_4.spendcairn.ui.home

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.Summary
import io.github.rj_4.spendcairn.data.SummaryFilter
import io.github.rj_4.spendcairn.data.SummaryPeriod
import io.github.rj_4.spendcairn.data.madeUpSummary
import io.github.rj_4.spendcairn.ui.expense.PeriodChoice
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

private val FIRST_DAY = LocalDate.of(2026, 4, 1)
private val LAST_DAY = LocalDate.of(2026, 12, 23)

/** Tests what the home screen asks the server for and what it then shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val expenses = FakeExpenseRepository()

    /** The date in India. A test moves it on. */
    private var today = LocalDate.of(2026, 12, 29)

    /** Every period that was asked for. */
    private val asked = mutableListOf<SummaryFilter>()

    /** What the server answers. A test replaces it. */
    private var answer: suspend (SummaryFilter) -> ApiResult<Summary> =
        { ApiResult.Success(madeUpSummary()) }

    /** Runs the ViewModel's coroutines on test time, and records the requests. Throws no exceptions. */
    @Before
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
        expenses.onSummary = { filter ->
            asked += filter
            answer(filter)
        }
    }

    /** Restores the main dispatcher. Throws no exceptions. */
    @After
    fun resetMain() = Dispatchers.resetMain()

    /**
     * Creates the ViewModel, as showing Home does, and lets it finish.
     *
     * Throws no exceptions.
     *
     * @return the ViewModel.
     */
    private fun TestScope.open(): HomeViewModel {
        val viewModel = HomeViewModel(expenses) { today }
        advanceUntilIdle()
        return viewModel
    }

    /**
     * Gets the summary that is shown.
     *
     * @return the summary.
     * @throws ClassCastException if it is loading or failed.
     */
    private fun HomeViewModel.summary() = (state.value.content as HomeContent.Loaded).summary

    /**
     * Home first asks for the current month and shows "My expenses".
     *
     * @throws AssertionError if it asks for or shows something else.
     */
    @Test
    fun home1_opensOnTheCurrentMonth() = runTest {
        val viewModel = open()

        assertEquals(listOf(SummaryFilter()), asked)
        assertEquals(SummaryPeriod.CURRENT_MONTH, viewModel.state.value.filter.period)
        assertEquals(HomeView.MY_EXPENSES, viewModel.state.value.view)
        assertEquals(madeUpSummary(), viewModel.summary())
    }

    /**
     * Switching the view asks for nothing, because the answer has both.
     *
     * @throws AssertionError if a request is made or the view does not change.
     */
    @Test
    fun home3_switchingTheViewAsksNothing() = runTest {
        val viewModel = open()

        viewModel.show(HomeView.TOTAL_PAID)
        advanceUntilIdle()

        assertEquals(HomeView.TOTAL_PAID, viewModel.state.value.view)
        assertEquals(1, asked.size)
    }

    /**
     * The arrow back goes on for as long as it is tapped, and the arrow forward comes back but not
     * past the current period.
     *
     * @throws AssertionError if another period is asked for.
     */
    @Test
    fun home1_theArrowsStepByTheUnitAndStopAtTheCurrentOne() = runTest {
        val viewModel = open()
        viewModel.choose(SummaryFilter(SummaryPeriod.CURRENT_YEAR, back = 1))
        advanceUntilIdle()

        viewModel.earlier()
        advanceUntilIdle()
        viewModel.earlier()
        advanceUntilIdle()
        repeat(4) {
            viewModel.later()
            advanceUntilIdle()
        }

        assertEquals(
            listOf(1, 2, 3, 2, 1, 0).map { SummaryFilter(SummaryPeriod.CURRENT_YEAR, back = it) },
            asked.drop(1),
        )
        assertEquals(0, viewModel.state.value.filter.back)
    }

    /**
     * The date changed while Home was open, so "one back" would be counted from another day than
     * the title says. A tap on an arrow then only loads the shown choice again, and the next tap
     * steps.
     *
     * @throws AssertionError if the first tap steps, or the second one does not.
     */
    @Test
    fun home1_anArrowAfterMidnightOnlyLoadsAgain() = runTest {
        val viewModel = open()
        viewModel.choose(SummaryFilter(back = 1))
        advanceUntilIdle()
        asked.clear()

        today = LocalDate.of(2027, 1, 1)
        viewModel.earlier()
        advanceUntilIdle()

        // The same month as before, which is now one further back.
        assertEquals(listOf(SummaryFilter(back = 2)), asked)
        assertEquals(today, viewModel.state.value.today)

        viewModel.later()
        advanceUntilIdle()

        assertEquals(SummaryFilter(back = 1), asked.last())
    }

    /**
     * A month chosen by name stays that month when the month turns, and the stone's list is the
     * same month.
     *
     * @throws AssertionError if another month is asked for.
     */
    @Test
    fun home1_aChosenMonthStaysTheSameOnANewMonth() = runTest {
        today = LocalDate.of(2026, 12, 31)
        val viewModel = open()
        viewModel.choose(PeriodChoice.Month(YearMonth.of(2026, 11)))
        advanceUntilIdle()

        today = LocalDate.of(2027, 1, 1)
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(SummaryFilter(back = 2), asked.last())
        assertEquals(2, viewModel.listFilter(Category.DINING)?.back)
    }

    /**
     * A year chosen by name stays that year when Home loads again in the next one, and the current
     * month stays the current one.
     *
     * @throws AssertionError if another period is asked for.
     */
    @Test
    fun home1_aChosenYearStaysTheSameOnANewYear() = runTest {
        today = LocalDate.of(2026, 12, 31)
        val viewModel = open()
        viewModel.choose(PeriodChoice.Year(2025))
        advanceUntilIdle()

        today = LocalDate.of(2027, 1, 1)
        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(SummaryFilter(SummaryPeriod.CURRENT_YEAR, back = 2), asked.last())

        viewModel.choose(SummaryFilter())
        advanceUntilIdle()
        today = LocalDate.of(2027, 2, 1)
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(SummaryFilter(), asked.last())
    }

    /**
     * A custom period has no period before or after.
     *
     * @throws AssertionError if an arrow asks for something.
     */
    @Test
    fun home1_aCustomPeriodHasNoArrows() = runTest {
        val viewModel = open()
        viewModel.openPeriods()

        viewModel.choose(PeriodChoice.Custom(FIRST_DAY, LAST_DAY))
        advanceUntilIdle()
        viewModel.earlier()
        viewModel.later()
        advanceUntilIdle()

        val custom = SummaryFilter(SummaryPeriod.CUSTOM, from = FIRST_DAY, to = LAST_DAY)
        assertEquals(listOf(SummaryFilter(), custom), asked)
        assertEquals(Choosing.NOTHING, viewModel.state.value.choosing)
    }

    /**
     * A month or year of the panel is asked for as the current one counted back from today.
     *
     * @throws AssertionError if it counts wrongly.
     */
    @Test
    fun home1_aChosenMonthOrYearIsCountedFromToday() = runTest {
        val viewModel = open()

        viewModel.choose(PeriodChoice.Month(YearMonth.of(2025, 11)))
        advanceUntilIdle()
        viewModel.choose(PeriodChoice.Year(2024))
        advanceUntilIdle()
        viewModel.choose(PeriodChoice.AllTime)
        advanceUntilIdle()

        assertEquals(
            listOf(
                SummaryFilter(),
                SummaryFilter(back = 13),
                SummaryFilter(SummaryPeriod.CURRENT_YEAR, back = 2),
                SummaryFilter(SummaryPeriod.ALL_TIME),
            ),
            asked,
        )
    }

    /**
     * "All time" has no earlier or later period, so the arrows ask for nothing.
     *
     * @throws AssertionError if something is asked.
     */
    @Test
    fun home1_allTimeHasNoArrows() = runTest {
        val viewModel = open()

        viewModel.choose(SummaryFilter(SummaryPeriod.ALL_TIME))
        advanceUntilIdle()
        viewModel.earlier()
        viewModel.later()
        advanceUntilIdle()

        assertEquals(listOf(SummaryFilter(), SummaryFilter(SummaryPeriod.ALL_TIME)), asked)
    }

    /**
     * The panel opens and closes without asking for anything.
     *
     * @throws AssertionError if it asks or stays open.
     */
    @Test
    fun home1_closingThePanelKeepsThePeriod() = runTest {
        val viewModel = open()

        viewModel.openPeriods()
        assertEquals(Choosing.PERIOD, viewModel.state.value.choosing)
        viewModel.closeChoosing()
        advanceUntilIdle()

        assertEquals(Choosing.NOTHING, viewModel.state.value.choosing)
        assertEquals(listOf(SummaryFilter()), asked)
    }

    /**
     * After an add, edit or delete, Home loads again.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun exp9_aChangeLoadsAgain() = runTest {
        val viewModel = open()
        val changed = madeUpSummary().copy(hasExpenses = false)
        answer = { ApiResult.Success(changed) }

        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(2, asked.size)
        assertEquals(changed, viewModel.summary())
    }

    /**
     * Coming back on the same day asks nothing, and on another day asks again.
     *
     * @throws AssertionError if it asks at the wrong time.
     */
    @Test
    fun home1_anotherDayLoadsAgain() = runTest {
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
     * A newer request cancels the older one, whose late answer is never shown.
     *
     * @throws AssertionError if the old answer replaces the new one.
     */
    @Test
    fun home1_aLateAnswerNeverReplacesANewerOne() = runTest {
        val late = CompletableDeferred<Summary>()
        val newer = madeUpSummary().copy(from = LocalDate.of(2026, 11, 1))
        answer = { filter ->
            ApiResult.Success(if (filter.back == 0) late.await() else newer)
        }
        val viewModel = open()
        assertEquals(HomeContent.Loading, viewModel.state.value.content)

        viewModel.earlier()
        advanceUntilIdle()
        late.complete(madeUpSummary())
        advanceUntilIdle()

        assertEquals(newer, viewModel.summary())
    }

    /**
     * A failed answer is shown with its reason, and "Retry" asks again.
     *
     * @throws AssertionError if the failure is missing or Retry does nothing.
     */
    @Test
    fun app3_aFailureCanBeRetried() = runTest {
        answer = { ApiResult.Failure(ApiFailure.NoConnection) }
        val viewModel = open()
        assertEquals(HomeContent.Failed(ApiFailure.NoConnection), viewModel.state.value.content)

        answer = { ApiResult.Success(madeUpSummary()) }
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(madeUpSummary(), viewModel.summary())
    }

    /**
     * A month and a year, also an earlier one, open the list with the same period and category.
     *
     * @throws AssertionError if the filter differs.
     */
    @Test
    fun home5_aMonthOrYearOpensTheListWithTheSamePeriod() = runTest {
        val viewModel = open()
        val dining = setOf(Category.DINING)

        assertEquals(ExpenseFilter(categories = dining), viewModel.listFilter(Category.DINING))

        viewModel.choose(SummaryFilter(SummaryPeriod.CURRENT_YEAR, back = 2))
        advanceUntilIdle()

        assertEquals(
            ExpenseFilter(ListPeriod.CURRENT_YEAR, dining, back = 2),
            viewModel.listFilter(Category.DINING),
        )
    }

    /**
     * Custom days open the list with the days of the answer.
     *
     * @throws AssertionError if the filter has other days.
     */
    @Test
    fun home5_mon10_customDaysOpenTheListWithTheDaysOfTheAnswer() = runTest {
        answer = { ApiResult.Success(madeUpSummary().copy(from = FIRST_DAY, to = LAST_DAY)) }
        val viewModel = open()
        viewModel.choose(PeriodChoice.Custom(FIRST_DAY, LAST_DAY))
        advanceUntilIdle()

        assertEquals(
            ExpenseFilter(ListPeriod.CUSTOM, setOf(Category.DINING), FIRST_DAY, LAST_DAY),
            viewModel.listFilter(Category.DINING),
        )
    }

    /**
     * After midnight the list's month counted from today may be another one than Home still
     * shows, so the days of the answer are used.
     *
     * @throws AssertionError if the named period is used.
     */
    @Test
    fun home5_afterMidnightTheShownDaysAreUsed() = runTest {
        val viewModel = open()
        today = today.plusDays(3)

        assertEquals(
            ExpenseFilter(
                ListPeriod.CUSTOM,
                setOf(Category.DINING),
                madeUpSummary().from,
                madeUpSummary().to,
            ),
            viewModel.listFilter(Category.DINING),
        )
    }

    /**
     * "All time" opens the list as "All time", also after midnight, and never as custom dates from
     * the first day of the answer.
     *
     * @throws AssertionError if the list gets another period.
     */
    @Test
    fun home5_allTimeAlwaysOpensTheListAsAllTime() = runTest {
        val viewModel = open()
        viewModel.choose(SummaryFilter(SummaryPeriod.ALL_TIME))
        advanceUntilIdle()
        val expected = ExpenseFilter(ListPeriod.ALL_TIME, setOf(Category.DINING))

        assertEquals(expected, viewModel.listFilter(Category.DINING))
        today = today.plusDays(3)
        assertEquals(expected, viewModel.listFilter(Category.DINING))
    }

    /**
     * Without an answer there is no filter.
     *
     * @throws AssertionError if there is one.
     */
    @Test
    fun home5_withoutAnAnswerThereIsNoFilter() = runTest {
        answer = { ApiResult.Failure(ApiFailure.NoConnection) }
        val viewModel = open()

        assertNull(viewModel.listFilter(Category.DINING))
    }
}
