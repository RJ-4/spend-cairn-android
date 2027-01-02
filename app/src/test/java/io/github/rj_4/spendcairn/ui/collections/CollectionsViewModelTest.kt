package io.github.rj_4.spendcairn.ui.collections

import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.CollectionFilter
import io.github.rj_4.spendcairn.data.CollectionList
import io.github.rj_4.spendcairn.data.CollectionPeriod
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.ui.expense.PeriodChoice
import java.time.LocalDate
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Tests what the list of collections asks the server for and what it then shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionsViewModelTest {
    private val expenses = FakeExpenseRepository()
    private val collections = FakeCollectionRepository(expenses)

    /** The date in India. A test moves it on. */
    private var today = LocalDate.of(2026, 12, 23)

    /** Every filter and order that was asked for. */
    private val asked = mutableListOf<Pair<CollectionFilter, ExpenseSort>>()

    /** The answer of every list. */
    private val answer = CollectionList(
        from = LocalDate.of(1900, 1, 1),
        to = LocalDate.of(2026, 12, 23),
        count = 0,
        sectioned = true,
        expenseYears = listOf(2026, 2025),
        sections = emptyList(),
    )

    /** Runs the ViewModel's coroutines on test time, and records the requests. Throws no exceptions. */
    @Before
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
        collections.onList = { filter, sort ->
            asked += filter to sort
            ApiResult.Success(answer)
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
     * @param saved the saved state it starts with.
     * @return the ViewModel.
     */
    private fun TestScope.open(saved: SavedStateHandle = SavedStateHandle()): CollectionsViewModel {
        val viewModel = CollectionsViewModel(collections, saved) { today }
        advanceUntilIdle()
        return viewModel
    }

    /**
     * The tab opens on all time and newest first, and keeps the server's years.
     *
     * @throws AssertionError if it asks for something else.
     */
    @Test
    fun col5_col8_opensOnAllTimeNewestFirst() = runTest {
        val viewModel = open()

        assertEquals(listOf(CollectionFilter() to ExpenseSort.NEWEST), asked)
        assertEquals(CollectionsContent.Loaded(answer), viewModel.state.value.content)
        assertEquals(listOf(2026, 2025), viewModel.state.value.expenseYears)
    }

    /**
     * A year is counted back from today, and the arrows step by a year but not into the future.
     *
     * @throws AssertionError if another year is asked for.
     */
    @Test
    fun col5_aYearAndItsArrows() = runTest {
        val viewModel = open()

        viewModel.choose(PeriodChoice.Year(2025))
        advanceUntilIdle()
        viewModel.earlier()
        advanceUntilIdle()
        viewModel.later()
        viewModel.later()
        advanceUntilIdle()
        viewModel.later()
        advanceUntilIdle()

        val year = CollectionFilter(CollectionPeriod.CURRENT_YEAR, back = 1)
        assertEquals(
            listOf(CollectionFilter(), year, year.copy(back = 2), year.copy(back = 0)),
            asked.map { it.first },
        )
    }

    /**
     * Custom dates are asked for with their days, and have no arrows.
     *
     * @throws AssertionError if another filter is asked for.
     */
    @Test
    fun col5_customDatesHaveNoArrows() = runTest {
        val viewModel = open()
        val from = LocalDate.of(2026, 4, 1)

        viewModel.choose(PeriodChoice.Custom(from, today))
        advanceUntilIdle()
        viewModel.earlier()
        advanceUntilIdle()

        assertEquals(
            CollectionFilter(CollectionPeriod.CUSTOM, from = from, to = today),
            asked.last().first,
        )
        assertEquals(2, asked.size)
    }

    /**
     * On a new day an arrow only loads the shown year again, and the screen loads again when it
     * comes back.
     *
     * @throws AssertionError if the tap steps, or nothing loads.
     */
    @Test
    fun col5_aNewDayLoadsAgain() = runTest {
        val viewModel = open()
        viewModel.choose(PeriodChoice.Year(2026))
        advanceUntilIdle()
        today = LocalDate.of(2027, 1, 1)

        viewModel.earlier()
        advanceUntilIdle()
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(0, asked.last().first.back)
        assertEquals(today, viewModel.state.value.today)
        assertEquals(3, asked.size)
    }

    /**
     * A year chosen by name stays that year when the list loads again in the next one, and what is
     * kept for the end of the process says so too.
     *
     * @throws AssertionError if another year is asked for.
     */
    @Test
    fun col5_aChosenYearStaysTheSameOnANewYear() = runTest {
        today = LocalDate.of(2026, 12, 31)
        val saved = SavedStateHandle()
        val viewModel = open(saved)
        viewModel.choose(PeriodChoice.Year(2025))
        advanceUntilIdle()
        val kept = saved.keys().associateWith { saved.get<Any>(it) }

        today = LocalDate.of(2027, 1, 1)
        viewModel.checkDate()
        advanceUntilIdle()

        val year = CollectionFilter(CollectionPeriod.CURRENT_YEAR, back = 2)
        assertEquals(year, asked.last().first)

        // Android ended the process before the year turned.
        val again = open(SavedStateHandle(kept))

        assertEquals(year, asked.last().first)
        assertEquals(year, again.state.value.filter)
    }

    /**
     * Another order is asked for once, and the period and search stay.
     *
     * @throws AssertionError if it is not asked for so.
     */
    @Test
    fun col8_anotherOrderKeepsThePeriodAndSearch() = runTest {
        val viewModel = open()
        viewModel.choose(PeriodChoice.Year(2026))
        viewModel.type("trip")

        viewModel.sortBy(ExpenseSort.AMOUNT_HIGH)
        advanceUntilIdle()
        viewModel.sortBy(ExpenseSort.AMOUNT_HIGH)
        advanceUntilIdle()

        assertEquals(
            CollectionFilter(CollectionPeriod.CURRENT_YEAR, search = "trip") to
                ExpenseSort.AMOUNT_HIGH,
            asked.last(),
        )
        assertEquals(2, asked.size)
    }

    /**
     * A search starts half a second after the last typed character, and closing the box clears it
     * at once.
     *
     * @throws AssertionError if the search is asked for at another time.
     */
    @Test
    fun col9_searchesAfterTypingStopsAndClosingClearsIt() = runTest {
        val viewModel = open()
        viewModel.openSearch()

        viewModel.type("mum")
        viewModel.type("mumbai ")
        advanceTimeBy(COLLECTIONS_SEARCH_DELAY_MILLIS - 1)
        runCurrent()
        assertEquals(1, asked.size)
        advanceUntilIdle()
        assertEquals("mumbai", asked.last().first.search)

        viewModel.closeSearch()
        runCurrent()

        assertFalse(viewModel.state.value.searching)
        assertEquals("", asked.last().first.search)
        assertEquals(3, asked.size)
    }

    /**
     * A search has at most 200 characters, and "Search all time" keeps it.
     *
     * @throws AssertionError if more is kept, or the words are lost.
     */
    @Test
    fun col9_aSearchHasAtMost200CharactersAndStaysForAllTime() = runTest {
        val viewModel = open()
        viewModel.choose(PeriodChoice.Year(2025))
        viewModel.type("a".repeat(201))

        viewModel.showAllTime()
        advanceUntilIdle()

        assertEquals(CollectionFilter(search = "a".repeat(200)), asked.last().first)
    }

    /**
     * A change of an expense or a collection loads the list again.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun col1_aChangeLoadsTheListAgain() = runTest {
        open()

        expenses.changes.value++
        advanceUntilIdle()

        assertEquals(2, asked.size)
    }

    /**
     * Period, order, search and the open box are there again after Android ended the process.
     *
     * @throws AssertionError if one is lost.
     */
    @Test
    fun col5_theChoicesSurviveTheEndOfTheProcess() = runTest {
        val saved = SavedStateHandle()
        val first = open(saved)
        first.choose(PeriodChoice.Custom(LocalDate.of(2026, 4, 1), today))
        first.sortBy(ExpenseSort.OLDEST)
        first.openSearch()
        first.type("trip")
        advanceUntilIdle()

        val again = open(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))

        assertEquals(first.state.value.filter, again.state.value.filter)
        assertEquals(ExpenseSort.OLDEST, again.state.value.sort)
        assertEquals("trip", again.state.value.typed)
        assertTrue(again.state.value.searching)
    }

    /**
     * A new request cancels the one before, so that a late answer never shows, and a failure can be
     * retried.
     *
     * @throws AssertionError if the old answer shows or Retry asks for nothing.
     */
    @Test
    fun col5_aLateAnswerNeverShowsAndRetryAsksAgain() = runTest {
        val late = CompletableDeferred<ApiResult<CollectionList>>()
        collections.onList = { filter, _ ->
            if (filter.period == CollectionPeriod.ALL_TIME) late.await()
            else ApiResult.Failure(ApiFailure.NoConnection)
        }
        val viewModel = open()

        viewModel.choose(PeriodChoice.Year(2026))
        advanceUntilIdle()
        late.complete(ApiResult.Success(answer))
        advanceUntilIdle()

        assertEquals(
            CollectionsContent.Failed(ApiFailure.NoConnection),
            viewModel.state.value.content,
        )
        collections.onList = { _, _ -> ApiResult.Success(answer) }
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(CollectionsContent.Loaded(answer), viewModel.state.value.content)
    }
}
