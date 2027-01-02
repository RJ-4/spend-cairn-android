package io.github.rj_4.spendcairn.ui.collection

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.CollectionCount
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.data.madeUpExpense
import io.github.rj_4.spendcairn.ui.list.ExpenseListViewModel
import io.github.rj_4.spendcairn.ui.list.ListContent
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Tests choosing the expenses of a collection (COL-11). */
@OptIn(ExperimentalCoroutinesApi::class)
class ChooseViewModelTest {
    private val expenses = FakeExpenseRepository()
    private val storedExpenses = StoredExpenses(expenses)
    private val collections = FakeCollectionRepository(expenses)
    private val stored = StoredCollections(collections, storedExpenses)
    private val lunch = storedExpenses.put(madeUpExpense("lunch"))
    private val dinner = storedExpenses.put(madeUpExpense("dinner"))
    private val trip = stored.put("Made-up trip").id

    /** Runs the ViewModel's coroutines on test time. Throws no exceptions. */
    @Before
    fun setMain() = Dispatchers.setMain(StandardTestDispatcher())

    /** Restores the main dispatcher. Throws no exceptions. */
    @After
    fun resetMain() = Dispatchers.resetMain()

    /**
     * Creates the ViewModel and lets it load.
     *
     * Throws no exceptions.
     *
     * @return it.
     */
    private fun TestScope.open(): ChooseViewModel {
        val model = ChooseViewModel(trip, collections)
        advanceUntilIdle()
        return model
    }

    /**
     * Creates the ViewModel in a store that a test can clear, as closing the screen does.
     *
     * Throws no exceptions.
     *
     * @param store where it lives.
     * @return it.
     */
    private fun TestScope.openIn(store: ViewModelStore): ChooseViewModel {
        val factory = viewModelFactory { initializer { ChooseViewModel(trip, collections) } }
        val model = ViewModelProvider(store, factory)[ChooseViewModel::class.java]
        advanceUntilIdle()
        return model
    }

    /**
     * A count with two decimals.
     *
     * Throws no exceptions.
     *
     * @param expenses how many.
     * @param amount their total.
     * @return it.
     */
    private fun count(expenses: Int, amount: String) = CollectionCount(expenses, BigDecimal(amount))

    /** A tick and an untick are each saved, and the server's count is shown. */
    @Test
    fun col11SavesEachTickAndShowsTheServersCount() = runTest {
        val model = open()
        assertEquals("Made-up trip", model.state.name)
        assertEquals(count(0, "0.00"), model.state.count)

        model.toggle(lunch)
        assertTrue(model.ticked(lunch))
        advanceUntilIdle()
        assertEquals(count(1, "500.00"), model.state.count)
        model.toggle(lunch)
        advanceUntilIdle()

        assertFalse(model.ticked(lunch))
        assertEquals(count(0, "0.00"), model.state.count)
        assertTrue(stored.members(trip).isEmpty())
    }

    /** An expense that was in the collection when the list loaded is ticked. */
    @Test
    fun col11ShowsWhatIsInTheCollection() = runTest {
        stored.put("Other", expenseIds = arrayOf("lunch"))
        val model = open()

        assertFalse(model.ticked(storedExpenses.stored.getValue("lunch")))
        model.toggle(lunch)
        advanceUntilIdle()
        assertTrue(ChooseViewModel(trip, collections).ticked(storedExpenses.stored.getValue("lunch")))
    }

    /** A tick that fails is undone and said, until the next tap. */
    @Test
    fun undoesATickThatFailed() = runTest {
        val model = open()
        val adds = collections.onAddExpense
        collections.onAddExpense = { _, _ -> ApiResult.Failure(ApiFailure.NoConnection) }

        model.toggle(lunch)
        advanceUntilIdle()

        assertFalse(model.ticked(lunch))
        assertEquals(TickProblem(lunch.description, ApiFailure.NoConnection), model.state.problem)
        collections.onAddExpense = adds
        model.toggle(dinner)
        assertNull(model.state.problem)
    }

    /**
     * Writes go one at a time. A failure that a later tap overtook undoes nothing, and a failed last
     * tap goes back to what the server last said.
     */
    @Test
    fun keepsTheOrderOfTaps() = runTest {
        val model = open()
        val held = CompletableDeferred<Unit>()
        val sent = mutableListOf<String>()
        collections.onAddExpense = { _, id ->
            sent += "add $id"
            held.await()
            ApiResult.Failure(ApiFailure.NoConnection)
        }
        collections.onRemoveExpense = { _, id ->
            sent += "remove $id"
            ApiResult.Failure(ApiFailure.NoConnection)
        }

        model.toggle(lunch)
        model.toggle(lunch)
        advanceUntilIdle()
        assertEquals(listOf("add lunch"), sent)
        held.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("add lunch", "remove lunch"), sent)
        assertFalse(model.ticked(lunch))
    }

    /** A tick is sent also when the screen closes before its turn. */
    @Test
    fun sendsATickAfterTheScreenClosed() = runTest {
        val store = ViewModelStore()
        val factory = viewModelFactory { initializer { ChooseViewModel(trip, collections) } }
        val model = ViewModelProvider(store, factory)[ChooseViewModel::class.java]
        advanceUntilIdle()

        model.toggle(lunch)
        model.toggle(dinner)
        store.clear()
        advanceUntilIdle()

        assertEquals(setOf("lunch", "dinner"), stored.members(trip).map { it.id }.toSet())
    }

    /**
     * Ticks raise the changes once, when the screen closes, so that the other screens load once.
     */
    @Test
    fun col11Lim1TellsTheOtherScreensOnceWhenClosed() = runTest {
        val store = ViewModelStore()
        val model = openIn(store)

        model.toggle(lunch)
        model.toggle(dinner)
        advanceUntilIdle()
        assertEquals(0, collections.changes.value)
        store.clear()

        assertEquals(1, collections.changes.value)
    }

    /** A screen that closes while a tick is being saved tells the others when it is answered. */
    @Test
    fun col11TellsAfterTheLastAnswerWhenClosedEarly() = runTest {
        val held = CompletableDeferred<Unit>()
        val adds = collections.onAddExpense
        collections.onAddExpense = { id, expenseId ->
            held.await()
            adds(id, expenseId)
        }
        val store = ViewModelStore()
        val model = openIn(store)

        model.toggle(lunch)
        store.clear()
        advanceUntilIdle()
        assertEquals(0, collections.changes.value)
        held.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, collections.changes.value)
    }

    /** A tick whose answer was lost may be stored, so the other screens load too. */
    @Test
    fun col11TellsAfterATickWithAnUnknownOutcome() = runTest {
        val store = ViewModelStore()
        val model = openIn(store)
        stored.answersToLose = 1

        model.toggle(lunch)
        advanceUntilIdle()
        store.clear()

        assertEquals(1, collections.changes.value)
    }

    /** An expense that is gone makes the list load again, and a gone collection closes. */
    @Test
    fun findsOutWhatIsGone() = runTest {
        val model = open()
        storedExpenses.stored.remove("lunch")
        model.toggle(lunch)
        advanceUntilIdle()
        assertEquals(1, model.state.listStale)
        assertFalse(model.state.gone)

        stored.names.clear()
        model.toggle(dinner)
        advanceUntilIdle()

        assertTrue(model.state.gone)
        assertTrue(open().state.gone)
    }

    /** The list of the chooser does not load again after its own tick raised the changes. */
    @Test
    fun ownTicksDoNotReloadTheList() = runTest {
        var asked = 0
        val lists = expenses.onList
        expenses.onList = { filter, after ->
            asked++
            lists(filter, after)
        }
        val list = ExpenseListViewModel(
            expenses,
            SavedStateHandle(),
            today = { LocalDate.of(2026, 12, 23) },
            reloads = flowOf(0),
        )
        val model = open()

        model.toggle(lunch)
        advanceUntilIdle()

        assertEquals(1, asked)
        assertTrue(list.state.value.content is ListContent.Loaded)
    }

    /** A collection that did not arrive is asked for again, for Retry. Throws no exceptions. */
    @Test
    fun col11LoadsTheNameAgainOnRetry() = runTest {
        val gets = collections.onGet
        collections.onGet = { ApiResult.Failure(ApiFailure.NoConnection) }
        val model = open()
        assertNull(model.state.name)
        assertNull(model.state.count)

        collections.onGet = gets
        model.load()
        advanceUntilIdle()

        assertEquals("Made-up trip", model.state.name)
        assertEquals(count(0, "0.00"), model.state.count)
    }

    /**
     * While the name is not known, a saved tick has the server's count and asks for the name again.
     * Throws no exceptions.
     */
    @Test
    fun col11LoadsTheNameAfterASavedTick() = runTest {
        val gets = collections.onGet
        collections.onGet = { ApiResult.Failure(ApiFailure.NoConnection) }
        val model = open()
        collections.onGet = gets

        model.toggle(lunch)
        advanceUntilIdle()

        assertEquals("Made-up trip", model.state.name)
        assertEquals(count(1, "500.00"), model.state.count)
    }
}
