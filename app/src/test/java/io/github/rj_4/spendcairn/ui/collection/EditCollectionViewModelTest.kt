package io.github.rj_4.spendcairn.ui.collection

import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.data.madeUpExpense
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Tests renaming and deleting a collection (COL-3). */
@OptIn(ExperimentalCoroutinesApi::class)
class EditCollectionViewModelTest {
    private val expenses = FakeExpenseRepository()
    private val storedExpenses = StoredExpenses(expenses)
    private val collections = FakeCollectionRepository(expenses)
    private val stored = StoredCollections(collections, storedExpenses)
    private val drafts = SavedStateHandle()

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
        storedExpenses.put(madeUpExpense("lunch"))
        return stored.put("Made-up trip", expenseIds = arrayOf("lunch")).id
    }

    /**
     * Creates the ViewModel and lets it load.
     *
     * Throws no exceptions.
     *
     * @param id ID of the collection.
     * @return it.
     */
    private fun TestScope.open(id: String): EditCollectionViewModel {
        val model = EditCollectionViewModel(id, collections, drafts)
        advanceUntilIdle()
        return model
    }

    /**
     * The state with the field.
     *
     * @return it.
     * @throws ClassCastException if there is none.
     */
    private fun EditCollectionViewModel.opened() = state as EditCollectionState.Open

    /** A new name is sent, and the screen is done. Throws no exceptions. */
    @Test
    fun col3Renames() = runTest {
        val id = trip()
        val model = open(id)
        model.type("Made-up journey")

        model.save()
        advanceUntilIdle()

        assertEquals(EditCollectionState.Saved, model.state)
        assertEquals("Made-up journey", stored.names[id])
    }

    /** An unchanged name closes without a call. Throws no exceptions. */
    @Test
    fun anUnchangedNameSendsNothing() = runTest {
        val model = open(trip())
        collections.onRename = { _, _ -> throw AssertionError("not asked") }

        model.save()

        assertEquals(EditCollectionState.Saved, model.state)
    }

    /** A used name is said, and "Save changes" is off. Throws no exceptions. */
    @Test
    fun col1RefusesAUsedName() = runTest {
        val id = trip()
        stored.put("Made-up wedding")
        val model = open(id)
        model.type("made-up wedding")

        model.save()
        advanceUntilIdle()

        assertEquals(NameProblem.Used("made-up wedding"), model.opened().problem)
        assertFalse(model.opened().canSave)
    }

    /** Deleting keeps the expenses. Keeping closes the question. Throws no exceptions. */
    @Test
    fun col3DeletesAndKeepsTheExpenses() = runTest {
        val id = trip()
        val model = open(id)
        model.askToDelete()
        model.keep()
        assertNull(model.opened().question)

        model.askToDelete()
        model.delete()
        advanceUntilIdle()

        assertEquals(EditCollectionState.Gone, model.state)
        assertEquals(emptyMap<String, String>(), stored.names.toMap())
        assertEquals(setOf("lunch"), storedExpenses.stored.keys)
    }

    /** A delete that fails says why, and can be tried again. Throws no exceptions. */
    @Test
    fun saysWhyADeleteFailed() = runTest {
        val model = open(trip())
        val deletes = collections.onDelete
        collections.onDelete = { ApiResult.Failure(ApiFailure.NoConnection) }
        model.askToDelete()
        model.delete()
        advanceUntilIdle()
        assertEquals(ApiFailure.NoConnection, model.opened().question?.failure)

        collections.onDelete = deletes
        model.delete()
        advanceUntilIdle()

        assertEquals(EditCollectionState.Gone, model.state)
    }

    /** A collection deleted elsewhere counts as gone, on loading and saving. Throws no exceptions. */
    @Test
    fun aCollectionThatIsGoneCloses() = runTest {
        assertEquals(EditCollectionState.Gone, open("not-stored").state)
        val id = trip()
        val model = open(id)
        model.type("Made-up journey")
        stored.names.remove(id)

        model.save()
        advanceUntilIdle()

        assertEquals(EditCollectionState.Gone, model.state)
    }

    /** A failed load offers Retry, and the typed name stays. Throws no exceptions. */
    @Test
    fun retriesAFailedLoad() = runTest {
        val id = trip()
        drafts[NAME_KEY] = "Typed before"
        val answers = collections.onGet
        collections.onGet = { ApiResult.Failure(ApiFailure.NoConnection) }
        val model = open(id)
        assertEquals(EditCollectionState.NotLoaded(ApiFailure.NoConnection), model.state)

        collections.onGet = answers
        model.load()
        advanceUntilIdle()

        assertEquals("Typed before", model.opened().name)
    }

    /**
     * After a rename whose answer was lost, the old name is sent again, not taken for unchanged.
     * Throws no exceptions.
     */
    @Test
    fun col3SendsTheOldNameAfterARenameWithAnUnknownOutcome() = runTest {
        val id = trip()
        val model = open(id)
        model.type("Made-up journey")
        stored.answersToLose = 1
        model.save()
        advanceUntilIdle()

        model.type("Made-up trip")
        model.save()
        advanceUntilIdle()

        assertEquals(EditCollectionState.Saved, model.state)
        assertEquals("Made-up trip", stored.names[id])
    }
}
