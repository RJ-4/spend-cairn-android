package io.github.rj_4.spendcairn.ui.collection

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.data.madeUpExpense
import io.github.rj_4.spendcairn.data.madeUpPage
import java.time.LocalDate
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

/** Tests what the screen of one collection asks for and then shows (COL-10). */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionViewModelTest {
    private val expenses = FakeExpenseRepository()
    private val stored = StoredExpenses(expenses)
    private val collections = FakeCollectionRepository(expenses)
    private val storedCollections = StoredCollections(collections, stored)

    /** The date in India. A test moves it on. */
    private var today = LocalDate.of(2026, 12, 23)

    /** Runs the ViewModel's coroutines on test time. Throws no exceptions. */
    @Before
    fun setMain() = Dispatchers.setMain(StandardTestDispatcher())

    /** Restores the main dispatcher. Throws no exceptions. */
    @After
    fun resetMain() = Dispatchers.resetMain()

    /**
     * Stores a collection with one expense.
     *
     * Throws no exceptions.
     *
     * @return its ID.
     */
    private fun trip(): String {
        stored.put(madeUpExpense("lunch"))
        return storedCollections.put("Made-up trip", expenseIds = arrayOf("lunch")).id
    }

    /**
     * Creates the ViewModel and lets it finish.
     *
     * Throws no exceptions.
     *
     * @param id ID of the collection.
     * @return the ViewModel.
     */
    private fun TestScope.open(id: String): CollectionViewModel {
        val viewModel = CollectionViewModel(id, collections, expenses) { today }
        advanceUntilIdle()
        return viewModel
    }

    /**
     * What the screen shows of a loaded collection.
     *
     * @return the content.
     * @throws ClassCastException if it is not loaded.
     */
    private fun CollectionViewModel.loaded() = state.value.content as CollectionContent.Loaded

    /**
     * It shows the server's totals and all the collection's expenses, asked for in all time.
     *
     * Throws no exceptions.
     */
    @Test
    fun col10ShowsTheCollectionAndItsExpenses() = runTest {
        val id = trip()
        val asked = mutableListOf<ExpenseFilter>()
        val stores = expenses.onList
        expenses.onList = { filter, after ->
            asked += filter
            stores(filter, after)
        }

        val viewModel = open(id)

        assertEquals("Made-up trip", viewModel.loaded().details.name)
        assertEquals(listOf("lunch"), viewModel.loaded().list.expenses.map { it.id })
        assertEquals(listOf(ExpenseFilter(ListPeriod.ALL_TIME, collection = id)), asked)
    }

    /** A change, such as a rename, loads it again. Throws no exceptions. */
    @Test
    fun loadsAgainAfterAChange() = runTest {
        val id = trip()
        val viewModel = open(id)

        collections.rename(id, "Made-up journey")
        advanceUntilIdle()

        assertEquals("Made-up journey", viewModel.loaded().details.name)
    }

    /** A collection that was deleted elsewhere says that it is gone. Throws no exceptions. */
    @Test
    fun aDeletedCollectionIsGone() = runTest {
        val viewModel = open("not-stored")

        assertEquals(CollectionContent.Gone, viewModel.state.value.content)
    }

    /** A failure is shown, and Retry asks again. Throws no exceptions. */
    @Test
    fun retriesAfterAFailure() = runTest {
        val id = trip()
        val answers = collections.onGet
        collections.onGet = { ApiResult.Failure(ApiFailure.NoConnection) }
        val viewModel = open(id)
        assertEquals(
            CollectionContent.Failed(ApiFailure.NoConnection),
            viewModel.state.value.content,
        )

        collections.onGet = answers
        viewModel.retry()
        advanceUntilIdle()

        assertEquals("Made-up trip", viewModel.loaded().details.name)
    }

    /**
     * The next page is added to the first, and one that fails is kept as failed until Retry.
     *
     * Throws no exceptions.
     */
    @Test
    fun loadsFurtherPages() = runTest {
        val id = trip()
        var fail = true
        expenses.onList = { _, after ->
            when {
                after == null -> ApiResult.Success(
                    madeUpPage(madeUpExpense("first"), nextCursor = "next"),
                )
                fail -> ApiResult.Failure(ApiFailure.NoConnection)
                else -> ApiResult.Success(madeUpPage(madeUpExpense("second")))
            }
        }
        val viewModel = open(id)

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(ApiFailure.NoConnection, viewModel.loaded().list.moreFailure)
        viewModel.loadMore()
        fail = false
        viewModel.retryMore()
        advanceUntilIdle()

        assertEquals(listOf("first", "second"), viewModel.loaded().list.expenses.map { it.id })
    }

    /** On another day it loads again, so that "Today" is right. Throws no exceptions. */
    @Test
    fun loadsAgainOnANewDay() = runTest {
        val viewModel = open(trip())

        viewModel.checkDate()
        assertEquals(LocalDate.of(2026, 12, 23), viewModel.state.value.today)
        today = LocalDate.of(2026, 12, 24)
        viewModel.checkDate()
        advanceUntilIdle()

        assertEquals(today, viewModel.state.value.today)
    }

    /** While expenses are chosen, changes do not load it. It loads once afterwards. */
    @Test
    fun loadsOnceAfterChoosing() = runTest {
        val id = trip()
        val viewModel = open(id)
        var asked = 0
        val gets = collections.onGet
        collections.onGet = { asked++; gets(it) }

        viewModel.hold(true)
        collections.rename(id, "Made-up journey")
        advanceUntilIdle()
        assertEquals(0, asked)
        viewModel.hold(false)
        advanceUntilIdle()
        viewModel.hold(false)
        advanceUntilIdle()

        assertEquals(1, asked)
        assertEquals("Made-up journey", viewModel.loaded().details.name)
    }
}
