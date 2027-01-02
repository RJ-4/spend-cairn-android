package io.github.rj_4.spendcairn.ui.list

import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpensePage
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.madeUpDayTotal
import io.github.rj_4.spendcairn.data.madeUpExpense
import io.github.rj_4.spendcairn.data.madeUpPage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import io.github.rj_4.spendcairn.ui.expense.PeriodChoice
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/** Two made-up expenses of different days. */
private val LUNCH = madeUpExpense("lunch")
private val RENT = madeUpExpense("rent").copy(date = LocalDate.of(2026, 12, 1))

/** The list as it opens, searched for one word. */
private val SWIGGY = ExpenseFilter(search = "swiggy")

/** Tests what the expense list asks the server for and what it then shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseListViewModelTest {
    private val expenses = FakeExpenseRepository()

    /** The date in India. A test moves it on. */
    private var today = LocalDate.of(2026, 12, 23)

    /** Every request for a page: the filter, and the page before for a further one. */
    private val asked = mutableListOf<Pair<ExpenseFilter, ExpensePage?>>()

    /** What the server answers. A test replaces it. */
    private var answer: (ExpenseFilter, ExpensePage?) -> ApiResult<ExpensePage> =
        { _, _ -> ApiResult.Success(madeUpPage(LUNCH)) }

    /** Runs the ViewModel's coroutines on test time, and records the requests. Throws no exceptions. */
    @Before
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
        expenses.onList = { filter, after ->
            asked += filter to after
            answer(filter, after)
        }
    }

    /** Restores the main dispatcher. Throws no exceptions. */
    @After
    fun resetMain() = Dispatchers.resetMain()

    /**
     * Creates the ViewModel, as showing the list does, and lets it finish.
     *
     * Throws no exceptions.
     *
     * @param saved the saved state it starts with.
     * @return the ViewModel.
     */
    private fun TestScope.open(saved: SavedStateHandle = SavedStateHandle()): ExpenseListViewModel {
        val viewModel = ExpenseListViewModel(expenses, saved) { today }
        advanceUntilIdle()
        return viewModel
    }

    /**
     * Gets the loaded list.
     *
     * @return what the list shows.
     * @throws ClassCastException if it is loading or failed.
     */
    private fun ExpenseListViewModel.loaded() = state.value.content as ListContent.Loaded

    /**
     * Chooses a filter on the filter screen and shows it.
     *
     * Throws no exceptions.
     *
     * @param viewModel the ViewModel.
     * @param filter what to choose.
     */
    private fun TestScope.show(viewModel: ExpenseListViewModel, filter: ExpenseFilter) {
        viewModel.openFilter()
        viewModel.editFilter(filter)
        viewModel.applyFilter()
        advanceUntilIdle()
    }

    /**
     * The list first asks for the current month with all categories.
     *
     * @throws AssertionError if it asks for something else.
     */
    @Test
    fun list1_opensOnTheCurrentMonth() = runTest {
        val viewModel = open()

        assertEquals(listOf<Pair<ExpenseFilter, ExpensePage?>>(ExpenseFilter() to null), asked)
        assertEquals(ListPeriod.CURRENT_MONTH, viewModel.state.value.filter.period)
        assertEquals(listOf(LUNCH), viewModel.loaded().expenses)
    }

    /**
     * The totals are the server's, also when the loaded expenses add up to something else.
     *
     * @throws AssertionError if a total was calculated.
     */
    @Test
    fun list3_theTotalsAreTheServers() = runTest {
        val viewModel = open()

        assertEquals(BigDecimal("52423.50"), viewModel.loaded().latest.totals.myExpenseAmount)
    }

    /**
     * The day totals are the server's, also when the loaded expenses add up to something else. An
     * answer without them, as of an older server, leaves none.
     *
     * @throws AssertionError if a day total was calculated or lost.
     */
    @Test
    fun list5_theDayTotalsAreTheServers() = runTest {
        answer = { _, _ ->
            ApiResult.Success(madeUpPage(LUNCH, days = listOf(madeUpDayTotal(21, "4321.50"))))
        }
        val viewModel = open()
        assertEquals(mapOf(LUNCH.date to BigDecimal("4321.50")), viewModel.loaded().dayTotals)

        answer = { _, _ -> ApiResult.Success(madeUpPage(LUNCH)) }
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(emptyMap<LocalDate, BigDecimal>(), viewModel.loaded().dayTotals)
    }

    /**
     * The figures of all loaded pages are kept, and a later page's figure for a day replaces the
     * earlier one. A next page that fails changes none.
     *
     * @throws AssertionError if a figure is lost, added to another or not replaced.
     */
    @Test
    fun list5_aLaterPagesFigureReplacesTheEarlierOne() = runTest {
        val first = madeUpPage(
            madeUpExpense("new"),
            LUNCH,
            nextCursor = "made-up-cursor",
            days = listOf(madeUpDayTotal(23, "10.00"), madeUpDayTotal(21, "700.00")),
        )
        val second = madeUpPage(
            madeUpExpense("late"),
            RENT,
            days = listOf(madeUpDayTotal(21, "750.00"), madeUpDayTotal(1, "18000.00")),
        )
        var online = false
        answer = { _, after ->
            when {
                after == null -> ApiResult.Success(first)
                online -> ApiResult.Success(second)
                else -> ApiResult.Failure(ApiFailure.NoConnection)
            }
        }
        val viewModel = open()
        val shown = viewModel.loaded().dayTotals

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(shown, viewModel.loaded().dayTotals)
        online = true
        viewModel.retryMore()
        advanceUntilIdle()

        assertEquals(
            mapOf(
                LocalDate.of(2026, 12, 23) to BigDecimal("10.00"),
                LocalDate.of(2026, 12, 21) to BigDecimal("750.00"),
                LocalDate.of(2026, 12, 1) to BigDecimal("18000.00"),
            ),
            viewModel.loaded().dayTotals,
        )
    }

    /**
     * After a change the list starts again, and no day total of before stays.
     *
     * @throws AssertionError if an old figure is still there.
     */
    @Test
    fun list5_exp9_aChangeDropsTheOldDayTotals() = runTest {
        answer = { _, _ ->
            ApiResult.Success(
                madeUpPage(
                    LUNCH,
                    RENT,
                    days = listOf(madeUpDayTotal(21, "500.00"), madeUpDayTotal(1, "500.00")),
                ),
            )
        }
        val viewModel = open()
        answer = { _, _ ->
            ApiResult.Success(madeUpPage(LUNCH, days = listOf(madeUpDayTotal(21, "900.00"))))
        }

        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(mapOf(LUNCH.date to BigDecimal("900.00")), viewModel.loaded().dayTotals)
    }

    /**
     * A period and categories are asked for together, and only after "Show expenses".
     *
     * @throws AssertionError if the request is wrong, or comes too early.
     */
    @Test
    fun list2_periodAndCategoriesAreCombined() = runTest {
        val viewModel = open()
        val filter = ExpenseFilter(ListPeriod.ALL_TIME, setOf(Category.DINING, Category.HEALTH))

        viewModel.openFilter()
        viewModel.editFilter(filter)
        advanceUntilIdle()
        assertEquals(1, asked.size)
        viewModel.applyFilter()
        advanceUntilIdle()

        assertEquals(filter to null, asked.last())
        assertEquals(filter, viewModel.state.value.filter)
        assertNull(viewModel.state.value.draft)
    }

    /**
     * Closing the filter screen leaves the list as it was.
     *
     * @throws AssertionError if the filter changes or something is asked for.
     */
    @Test
    fun list2_closingTheFilterScreenChangesNothing() = runTest {
        val viewModel = open()

        viewModel.openFilter()
        viewModel.editFilter(ExpenseFilter(back = 1))
        viewModel.closeFilter()
        // A choice that arrives after the screen is closed does not open it again.
        viewModel.editFilter(ExpenseFilter(ListPeriod.ALL_TIME))
        viewModel.applyFilter()
        advanceUntilIdle()

        assertEquals(ExpenseFilter(), viewModel.state.value.filter)
        assertNull(viewModel.state.value.draft)
        assertEquals(1, asked.size)
    }

    /**
     * "Clear filters" goes back to the current month and all categories.
     *
     * @throws AssertionError if another filter is asked for.
     */
    @Test
    fun list1_clearingTheFiltersReturnsToTheCurrentMonth() = runTest {
        val viewModel = open()
        show(viewModel, ExpenseFilter(categories = setOf(Category.TRAVEL), back = 1))

        viewModel.clearFilters()
        advanceUntilIdle()

        assertEquals(ExpenseFilter() to null, asked.last())
        assertEquals(ExpenseFilter(), viewModel.state.value.filter)
    }

    /**
     * The next page is added to the list, and its totals are then shown.
     *
     * @throws AssertionError if the page before is not passed on, or the list is wrong.
     */
    @Test
    fun list4_theNextPageIsAddedAfterTheLoadedOnes() = runTest {
        val first = madeUpPage(LUNCH, nextCursor = "made-up-cursor")
        val second = madeUpPage(RENT, mine = "52000.00")
        answer = { _, after -> ApiResult.Success(if (after == null) first else second) }
        val viewModel = open()

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(ExpenseFilter() to first, asked.last())
        assertEquals(listOf(LUNCH, RENT), viewModel.loaded().expenses)
        assertEquals(second, viewModel.loaded().latest)
    }

    /**
     * A page is asked for once, and nothing is asked for after the last one.
     *
     * @throws AssertionError if there are more requests.
     */
    @Test
    fun list4_noPageIsAskedForTwiceOrAfterTheLastOne() = runTest {
        answer = { _, after ->
            ApiResult.Success(
                if (after == null) madeUpPage(LUNCH, nextCursor = "made-up-cursor") else madeUpPage(RENT),
            )
        }
        val viewModel = open()

        viewModel.loadMore()
        viewModel.loadMore()
        advanceUntilIdle()
        viewModel.loadMore()
        viewModel.retryMore()
        advanceUntilIdle()

        assertEquals(2, asked.size)
    }

    /**
     * A next page that fails keeps the loaded expenses, waits for Retry and then arrives.
     *
     * @throws AssertionError if the list is lost, or the page is asked for by itself.
     */
    @Test
    fun list4_aFailedNextPageCanBeRetried() = runTest {
        val first = madeUpPage(LUNCH, nextCursor = "made-up-cursor")
        var online = false
        answer = { _, after ->
            when {
                after == null -> ApiResult.Success(first)
                online -> ApiResult.Success(madeUpPage(RENT))
                else -> ApiResult.Failure(ApiFailure.NoConnection)
            }
        }
        val viewModel = open()

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(ApiFailure.NoConnection, viewModel.loaded().moreFailure)
        assertEquals(listOf(LUNCH), viewModel.loaded().expenses)
        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(2, asked.size)

        online = true
        viewModel.retryMore()
        advanceUntilIdle()

        assertEquals(ExpenseFilter() to first, asked.last())
        assertEquals(listOf(LUNCH, RENT), viewModel.loaded().expenses)
        assertNull(viewModel.loaded().moreFailure)
    }

    /**
     * An expense that comes again on a later page, after its date was edited elsewhere, is shown
     * once. The list on the screen could not show it twice.
     *
     * @throws AssertionError if it is in the list twice.
     */
    @Test
    fun list4_anExpenseThatComesAgainIsShownOnce() = runTest {
        answer = { _, after ->
            ApiResult.Success(
                if (after == null) {
                    madeUpPage(LUNCH, nextCursor = "made-up-cursor")
                } else {
                    madeUpPage(LUNCH, RENT)
                },
            )
        }
        val viewModel = open()

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(LUNCH, RENT), viewModel.loaded().expenses)
    }

    /**
     * A late answer for the old filter does not replace the answer for the new one.
     *
     * @throws AssertionError if the old expenses or totals show.
     */
    @Test
    fun list2_aLateAnswerForAnOldFilterNeverReplacesTheNewOne() = runTest {
        val late = CompletableDeferred<Unit>()
        expenses.onList = { filter, _ ->
            if (filter == ExpenseFilter()) {
                late.await()
                ApiResult.Success(madeUpPage(LUNCH))
            } else {
                ApiResult.Success(madeUpPage(RENT, mine = "18000.00"))
            }
        }
        val viewModel = open()

        show(viewModel, ExpenseFilter(categories = setOf(Category.OTHER_HOUSEHOLD)))
        late.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(RENT), viewModel.loaded().expenses)
        assertEquals(BigDecimal("18000.00"), viewModel.loaded().latest.totals.myExpenseAmount)
    }

    /**
     * A next page that arrives after the filter changed is not added to the new list.
     *
     * @throws AssertionError if it is.
     */
    @Test
    fun list4_aLateNextPageNeverReachesANewList() = runTest {
        val late = CompletableDeferred<Unit>()
        expenses.onList = { filter, after ->
            when {
                after != null -> {
                    late.await()
                    ApiResult.Success(madeUpPage(madeUpExpense("old")))
                }
                filter == ExpenseFilter() ->
                    ApiResult.Success(madeUpPage(LUNCH, nextCursor = "made-up-cursor"))
                else -> ApiResult.Success(madeUpPage(RENT))
            }
        }
        val viewModel = open()
        viewModel.loadMore()
        advanceUntilIdle()

        show(viewModel, ExpenseFilter(ListPeriod.CURRENT_YEAR))
        late.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(RENT), viewModel.loaded().expenses)
    }

    /**
     * After a change of an expense the list is loaded again, and until then no old total shows.
     *
     * @throws AssertionError if it is not asked for again, or old data stays.
     */
    @Test
    fun exp9_loadsAgainAfterAChange() = runTest {
        val viewModel = open()
        val saved = CompletableDeferred<Unit>()
        expenses.onList = { _, _ ->
            saved.await()
            ApiResult.Success(madeUpPage(LUNCH, RENT, mine = "70423.50"))
        }

        expenses.changes.value++
        advanceUntilIdle()
        assertEquals(ListContent.Loading, viewModel.state.value.content)
        saved.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(LUNCH, RENT), viewModel.loaded().expenses)
        assertEquals(BigDecimal("70423.50"), viewModel.loaded().latest.totals.myExpenseAmount)
    }

    /**
     * A change keeps the filter that the user chose.
     *
     * @throws AssertionError if another filter is asked for.
     */
    @Test
    fun exp9_loadsAgainWithTheChosenFilter() = runTest {
        val viewModel = open()
        val filter = ExpenseFilter(categories = setOf(Category.DINING), back = 1)
        show(viewModel, filter)

        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(filter to null, asked.last())
        assertEquals(3, asked.size)
    }

    /**
     * The screen that comes back on another day loads the list again, with the chosen filter. On
     * the same day it asks for nothing.
     *
     * @throws AssertionError if the old day stays, or a list is asked for without need.
     */
    @Test
    fun list1_loadsAgainWhenTheDateHasChanged() = runTest {
        val viewModel = open()
        val filter = ExpenseFilter(back = 1)
        show(viewModel, filter)

        viewModel.checkDate()
        advanceUntilIdle()
        assertEquals(2, asked.size)

        today = today.plusDays(1)
        viewModel.checkDate()
        advanceUntilIdle()
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(filter to null, asked.last())
        assertEquals(3, asked.size)
        assertEquals(today, viewModel.state.value.today)
    }

    /**
     * A month chosen by name stays that month when the month turns, also on the open filter screen.
     *
     * @throws AssertionError if another month is asked for.
     */
    @Test
    fun list1_aChosenMonthStaysTheSameOnANewMonth() = runTest {
        today = LocalDate.of(2026, 12, 31)
        val viewModel = open()
        viewModel.choose(PeriodChoice.Month(YearMonth.of(2026, 11)))
        advanceUntilIdle()
        viewModel.openFilter()

        today = LocalDate.of(2027, 1, 1)
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(ExpenseFilter(back = 2) to null, asked.last())
        assertEquals(ExpenseFilter(back = 2), viewModel.state.value.draft)
        viewModel.applyFilter()
        advanceUntilIdle()
        assertEquals(ExpenseFilter(back = 2) to null, asked.last())
    }

    /**
     * A year chosen by name stays that year when the list loads again in the next one, such as
     * after a save. The current month stays the current one.
     *
     * @throws AssertionError if another period is asked for.
     */
    @Test
    fun list1_aChosenYearStaysTheSameOnANewYear() = runTest {
        today = LocalDate.of(2026, 12, 31)
        val viewModel = open()
        viewModel.choose(PeriodChoice.Year(2025))
        advanceUntilIdle()

        today = LocalDate.of(2027, 1, 1)
        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(ExpenseFilter(ListPeriod.CURRENT_YEAR, back = 2) to null, asked.last())

        viewModel.clearFilters()
        advanceUntilIdle()
        today = LocalDate.of(2027, 2, 1)
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(ExpenseFilter() to null, asked.last())
    }

    /**
     * A period chosen after midnight, before the list loaded again, is counted from the new day
     * only once.
     *
     * @throws AssertionError if it is counted twice.
     */
    @Test
    fun list1_aPeriodChosenOnANewDayIsCountedOnce() = runTest {
        today = LocalDate.of(2026, 12, 31)
        val viewModel = open()

        today = LocalDate.of(2027, 1, 1)
        viewModel.choose(PeriodChoice.Month(YearMonth.of(2026, 12)))
        advanceUntilIdle()

        assertEquals(ExpenseFilter(back = 1) to null, asked.last())
    }

    /**
     * A chosen month or year is asked for as the current one counted back, custom days with their
     * dates and "All time" by its name. Categories and what was typed stay.
     *
     * @throws AssertionError if another filter is asked for.
     */
    @Test
    fun list1_aChosenPeriodKeepsTheCategoriesAndTheSearch() = runTest {
        val viewModel = open()
        val dining = setOf(Category.DINING)
        show(viewModel, ExpenseFilter(categories = dining))
        viewModel.type("tea")
        val from = today.minusDays(3)

        val choices = listOf(
            PeriodChoice.Month(YearMonth.from(today).minusMonths(2)) to
                ExpenseFilter(categories = dining, search = "tea", back = 2),
            PeriodChoice.Year(today.year - 1) to
                ExpenseFilter(ListPeriod.CURRENT_YEAR, dining, search = "tea", back = 1),
            PeriodChoice.Custom(from, today) to
                ExpenseFilter(ListPeriod.CUSTOM, dining, from, today, "tea"),
            PeriodChoice.AllTime to ExpenseFilter(ListPeriod.ALL_TIME, dining, search = "tea"),
        )
        choices.forEach { (choice, expected) ->
            viewModel.choose(choice)
            advanceUntilIdle()

            assertEquals("$choice", expected to null, asked.last())
        }
    }

    /**
     * The arrows step by a month or a year, and not past the current one.
     *
     * @throws AssertionError if another period is asked for.
     */
    @Test
    fun list1_theArrowsStepAndStopAtTheCurrentOne() = runTest {
        val viewModel = open()
        viewModel.choose(PeriodChoice.Year(today.year))
        advanceUntilIdle()
        asked.clear()

        viewModel.earlier()
        advanceUntilIdle()
        viewModel.earlier()
        advanceUntilIdle()
        repeat(3) {
            viewModel.later()
            advanceUntilIdle()
        }

        assertEquals(listOf(1, 2, 1, 0), asked.map { it.first.back })
    }

    /**
     * "All time" and custom days have no period before or after.
     *
     * @throws AssertionError if an arrow asks for something.
     */
    @Test
    fun list1_allTimeAndCustomDaysHaveNoArrows() = runTest {
        val viewModel = open()
        listOf(PeriodChoice.AllTime, PeriodChoice.Custom(today, today)).forEach {
            viewModel.choose(it)
            advanceUntilIdle()
            val count = asked.size

            viewModel.earlier()
            viewModel.later()
            advanceUntilIdle()

            assertEquals(count, asked.size)
        }
    }

    /**
     * The date changed while the list was open, so a step would be counted from another day than
     * the title says. The first tap then only loads the shown choice again.
     *
     * @throws AssertionError if the first tap steps.
     */
    @Test
    fun list1_anArrowAfterMidnightOnlyLoadsAgain() = runTest {
        val viewModel = open()
        today = today.plusDays(1)

        viewModel.earlier()
        advanceUntilIdle()

        assertEquals(ExpenseFilter() to null, asked.last())
        assertEquals(2, asked.size)

        viewModel.earlier()
        advanceUntilIdle()

        assertEquals(ExpenseFilter(back = 1) to null, asked.last())
    }

    /**
     * Without a connection the list says so, and Retry asks again.
     *
     * @throws AssertionError if the failure is lost or Retry does nothing.
     */
    @Test
    fun app3_withoutAConnectionRetryAsksAgain() = runTest {
        answer = { _, _ -> ApiResult.Failure(ApiFailure.NoConnection) }
        val viewModel = open()
        assertEquals(ListContent.Failed(ApiFailure.NoConnection), viewModel.state.value.content)
        // There is no next page to ask for.
        viewModel.loadMore()
        viewModel.retryMore()

        answer = { _, _ -> ApiResult.Success(madeUpPage(LUNCH)) }
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(listOf(LUNCH), viewModel.loaded().expenses)
        assertEquals(2, asked.size)
    }

    /**
     * A list that Home opens with a category asks for nothing but that (HOME-5).
     *
     * @throws AssertionError if another filter is asked for.
     */
    @Test
    fun home5_aListOpenedWithAFilterAsksOnlyForIt() = runTest {
        val dining = ExpenseFilter(categories = setOf(Category.DINING))

        val viewModel = ExpenseListViewModel(expenses, SavedStateHandle(), dining) { today }
        advanceUntilIdle()

        assertEquals(listOf<Pair<ExpenseFilter, ExpensePage?>>(dining to null), asked)
        assertEquals(dining, viewModel.state.value.filter)
    }

    /**
     * A list that is open already shows the filter that Home gives it, without what was open over
     * it (HOME-5).
     *
     * @throws AssertionError if the old filter or the filter screen stays.
     */
    @Test
    fun home5_anOpenListChangesToTheFilterFromHome() = runTest {
        val viewModel = open()
        viewModel.openFilter()
        val dining = ExpenseFilter(categories = setOf(Category.DINING))

        viewModel.show(dining)
        advanceUntilIdle()

        assertEquals(dining, viewModel.state.value.filter)
        assertNull(viewModel.state.value.draft)
        assertEquals(dining to null, asked.last())
    }

    /**
     * A search starts half a second after the last typed character, once, without spaces around
     * it, and with the period and categories of the list (LIST-6).
     *
     * @throws AssertionError if it starts earlier, more than once or with something else.
     */
    @Test
    fun list6_searchesHalfASecondAfterTypingStops() = runTest {
        val viewModel = open()
        asked.clear()

        viewModel.type("swi")
        advanceTimeBy(SEARCH_DELAY_MILLIS - 1)
        viewModel.type(" swiggy ")
        advanceTimeBy(SEARCH_DELAY_MILLIS)

        assertTrue(asked.isEmpty())
        assertEquals(" swiggy ", viewModel.state.value.typed)
        advanceUntilIdle()
        assertEquals(listOf<Pair<ExpenseFilter, ExpensePage?>>(SWIGGY to null), asked)
        assertEquals(SWIGGY, viewModel.state.value.filter)
        assertEquals(" swiggy ", viewModel.state.value.typed)
    }

    /**
     * The keyboard's Search key searches at once. The wait does not search again, and neither
     * does a second tap or a space more.
     *
     * @throws AssertionError if it waits or asks twice.
     */
    @Test
    fun list6_theSearchKeySearchesAtOnce() = runTest {
        val viewModel = open()
        asked.clear()

        viewModel.type("swiggy")
        viewModel.search()
        runCurrent()

        assertEquals(listOf<Pair<ExpenseFilter, ExpensePage?>>(SWIGGY to null), asked)
        viewModel.search()
        viewModel.type("swiggy ")
        advanceUntilIdle()
        assertEquals(1, asked.size)
    }

    /**
     * A new search cancels the one before, so that its late answer never shows.
     *
     * @throws AssertionError if the old answer replaces the new one.
     */
    @Test
    fun list6_aNewSearchCancelsTheOlderOne() = runTest {
        val viewModel = open()
        val old = CompletableDeferred<ApiResult<ExpensePage>>()
        expenses.onList = { filter, _ ->
            if (filter.search == "old") old.await() else ApiResult.Success(madeUpPage(RENT))
        }

        viewModel.type("old")
        advanceUntilIdle()
        viewModel.type("new")
        advanceUntilIdle()
        old.complete(ApiResult.Success(madeUpPage(LUNCH)))
        advanceUntilIdle()

        assertEquals(listOf(RENT), viewModel.loaded().expenses)
    }

    /**
     * The next page is asked for with the search.
     *
     * @throws AssertionError if the search is lost.
     */
    @Test
    fun list6_theNextPageKeepsTheSearch() = runTest {
        val first = madeUpPage(LUNCH, nextCursor = "made-up-cursor")
        answer = { _, after ->
            ApiResult.Success(if (after == null) first else madeUpPage(RENT))
        }
        val viewModel = open()
        viewModel.type("swiggy")
        advanceUntilIdle()

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(SWIGGY to first, asked.last())
    }

    /**
     * The box opens and closes, and closing it loads the list without a search, at once.
     *
     * @throws AssertionError if the box is in the wrong state or the search stays.
     */
    @Test
    fun list6_closingTheSearchClearsIt() = runTest {
        val viewModel = open()
        viewModel.openSearch()
        viewModel.type("swiggy")
        viewModel.search()
        runCurrent()
        assertTrue(viewModel.state.value.searching)

        viewModel.closeSearch()
        runCurrent()

        assertFalse(viewModel.state.value.searching)
        assertEquals("", viewModel.state.value.typed)
        assertEquals("", asked.last().first.search)
    }

    /**
     * Another period keeps the box open, also while it is empty, and a filter from Home closes it.
     *
     * @throws AssertionError if the box closes with a period or stays with Home's filter.
     */
    @Test
    fun list6_home5_thePeriodKeepsTheBoxAndHomeClosesIt() = runTest {
        val viewModel = open()
        viewModel.openSearch()

        viewModel.earlier()
        assertTrue(viewModel.state.value.searching)

        viewModel.show(ExpenseFilter(categories = setOf(Category.DINING)))
        assertFalse(viewModel.state.value.searching)
    }

    /**
     * The cross empties the field and loads the list without a search, at once.
     *
     * @throws AssertionError if the search stays or the list waits.
     */
    @Test
    fun list6_clearingTheSearchLoadsAtOnce() = runTest {
        val viewModel = open()
        viewModel.type("swiggy")
        advanceUntilIdle()
        asked.clear()

        viewModel.clearSearch()
        runCurrent()

        assertEquals("", viewModel.state.value.typed)
        assertEquals(listOf<Pair<ExpenseFilter, ExpensePage?>>(ExpenseFilter() to null), asked)
    }

    /**
     * "Search all time" keeps the words and the categories, also words typed just before.
     *
     * @throws AssertionError if another filter is asked for.
     */
    @Test
    fun list6_searchAllTimeKeepsTheWordsAndCategories() = runTest {
        val viewModel = open()
        val dining = setOf(Category.DINING)
        show(viewModel, ExpenseFilter(categories = dining))
        asked.clear()

        viewModel.type("swiggy")
        viewModel.searchAllTime()
        advanceUntilIdle()

        val wanted = ExpenseFilter(ListPeriod.ALL_TIME, dining, search = "swiggy")
        assertEquals(listOf<Pair<ExpenseFilter, ExpensePage?>>(wanted to null), asked)
        assertEquals("swiggy", viewModel.state.value.typed)
    }

    /**
     * The filter screen gets what was just typed, and the chosen period keeps it.
     *
     * @throws AssertionError if the search is lost.
     */
    @Test
    fun list6_theFilterScreenKeepsTheSearch() = runTest {
        val viewModel = open()

        viewModel.type("swiggy")
        viewModel.openFilter()

        assertEquals(SWIGGY, viewModel.state.value.draft)
        viewModel.applyFilter()
        advanceUntilIdle()
        assertEquals(SWIGGY, viewModel.state.value.filter)
        assertEquals("swiggy", viewModel.state.value.typed)
    }

    /**
     * A filter from Home has no search, and words that were being typed do not come back.
     *
     * @throws AssertionError if the old search stays or returns.
     */
    @Test
    fun list6_home5_aFilterFromHomeClearsTheSearch() = runTest {
        val viewModel = open()
        viewModel.type("swiggy")
        advanceUntilIdle()
        viewModel.type("swiggy dinner")
        val dining = ExpenseFilter(categories = setOf(Category.DINING))

        viewModel.show(dining)
        advanceUntilIdle()

        assertEquals("", viewModel.state.value.typed)
        assertEquals(dining, viewModel.state.value.filter)
        assertEquals(dining to null, asked.last())
    }

    /**
     * Only 200 characters are kept, counted as the server counts them.
     *
     * @throws AssertionError if more stay, or a character is cut in two.
     */
    @Test
    fun list6_mon8_aSearchHasAtMost200Characters() = runTest {
        val viewModel = open()

        viewModel.type("😀".repeat(201))
        advanceUntilIdle()

        assertEquals("😀".repeat(200), viewModel.state.value.filter.search)
    }

    /**
     * Another order loads the first page again, for the same filter (LIST-7).
     *
     * @throws AssertionError if the order is not asked for, or the filter changes.
     */
    @Test
    fun list7_anotherOrderLoadsTheFirstPageAgain() = runTest {
        val viewModel = open()
        val dining = ExpenseFilter(categories = setOf(Category.DINING), search = "swiggy")
        viewModel.show(dining)
        advanceUntilIdle()

        viewModel.sortBy(ExpenseSort.AMOUNT_HIGH)
        assertEquals(ListContent.Loading, viewModel.state.value.content)
        advanceUntilIdle()

        assertEquals(ExpenseSort.AMOUNT_HIGH, expenses.sorts.last())
        assertEquals(ExpenseSort.AMOUNT_HIGH, viewModel.state.value.sort)
        assertEquals(dining to null, asked.last())
        assertEquals(3, asked.size)
    }

    /**
     * Choosing the order that the list has asks for nothing.
     *
     * @throws AssertionError if the list is loaded again.
     */
    @Test
    fun list7_theSameOrderAsksForNothing() = runTest {
        val viewModel = open()

        viewModel.sortBy(ExpenseSort.NEWEST)
        advanceUntilIdle()

        assertEquals(1, asked.size)
    }

    /**
     * Words that were typed just before the order was chosen are searched for, once.
     *
     * @throws AssertionError if they are lost, or asked for twice.
     */
    @Test
    fun list7_list6_anotherOrderTakesWhatWasJustTyped() = runTest {
        val viewModel = open()

        viewModel.type(" swiggy ")
        viewModel.sortBy(ExpenseSort.OLDEST)
        advanceUntilIdle()

        assertEquals(SWIGGY, viewModel.state.value.filter)
        assertEquals(" swiggy ", viewModel.state.value.typed)
        assertEquals(2, asked.size)
    }

    /**
     * A further page, and a retry of it, keep the order of the first one.
     *
     * @throws AssertionError if a page is asked for in another order.
     */
    @Test
    fun list7_list4_furtherPagesKeepTheOrder() = runTest {
        var online = true
        answer = { _, after ->
            when {
                after == null ->
                    ApiResult.Success(madeUpPage(LUNCH, nextCursor = "made-up-cursor"))
                online -> ApiResult.Success(madeUpPage(RENT))
                else -> ApiResult.Failure(ApiFailure.NoConnection)
            }
        }
        val viewModel = open()
        viewModel.sortBy(ExpenseSort.AMOUNT_LOW)
        advanceUntilIdle()

        online = false
        viewModel.loadMore()
        advanceUntilIdle()
        online = true
        viewModel.retryMore()
        advanceUntilIdle()

        assertEquals(
            listOf(ExpenseSort.NEWEST) + List(3) { ExpenseSort.AMOUNT_LOW },
            expenses.sorts,
        )
        assertEquals(listOf(LUNCH, RENT), viewModel.loaded().expenses)
    }

    /**
     * The order stays when the filter changes in any way: the filter screen, "Clear filters",
     * "Search all time" and a category from Home.
     *
     * @throws AssertionError if one of them goes back to newest first.
     */
    @Test
    fun list7_theOrderStaysWhenTheFilterChanges() = runTest {
        val viewModel = open()
        viewModel.sortBy(ExpenseSort.AMOUNT_HIGH)
        advanceUntilIdle()

        show(viewModel, ExpenseFilter(back = 1))
        viewModel.clearFilters()
        advanceUntilIdle()
        viewModel.searchAllTime()
        advanceUntilIdle()
        viewModel.show(ExpenseFilter(categories = setOf(Category.DINING)))
        advanceUntilIdle()

        assertEquals(ExpenseSort.AMOUNT_HIGH, viewModel.state.value.sort)
        assertEquals(
            listOf(ExpenseSort.NEWEST) + List(5) { ExpenseSort.AMOUNT_HIGH },
            expenses.sorts,
        )
    }

    /**
     * A late answer in the old order does not replace the answer in the new one.
     *
     * @throws AssertionError if the old answer shows.
     */
    @Test
    fun list7_aLateAnswerOfTheOldOrderIsDropped() = runTest {
        val late = CompletableDeferred<Unit>()
        expenses.onList = { _, _ ->
            if (expenses.sorts.last() == ExpenseSort.NEWEST) {
                late.await()
                ApiResult.Success(madeUpPage(RENT))
            } else {
                ApiResult.Success(madeUpPage(LUNCH))
            }
        }
        val viewModel = open()

        viewModel.sortBy(ExpenseSort.OLDEST)
        advanceUntilIdle()
        late.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(LUNCH), viewModel.loaded().expenses)
    }

    /**
     * The order is there again after Android ended the process, and a list that Home then opens
     * has it too.
     *
     * @throws AssertionError if the new ViewModel asks in another order.
     */
    @Test
    fun list7_theOrderSurvivesTheEndOfTheProcess() = runTest {
        val saved = SavedStateHandle()
        open(saved).sortBy(ExpenseSort.OLDEST)
        advanceUntilIdle()
        // Android gives a new process a copy of what was saved.
        val restored = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) })

        val viewModel = open(restored)

        assertEquals(ExpenseSort.OLDEST, viewModel.state.value.sort)
        assertEquals(ExpenseSort.OLDEST, expenses.sorts.last())
    }

    /**
     * Logout empties the saved state, and the next list is newest first.
     *
     * @throws AssertionError if the order is still there.
     */
    @Test
    fun list7_anEmptiedSavedStateIsNewestFirst() = runTest {
        val saved = SavedStateHandle()
        open(saved).sortBy(ExpenseSort.OLDEST)
        advanceUntilIdle()

        saved.keys().toList().forEach { saved.remove<Any>(it) }

        assertEquals(ExpenseSort.NEWEST, open(saved).state.value.sort)
    }
}
