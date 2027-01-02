package io.github.rj_4.spendcairn.ui.collection

import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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

/** Tests creating a collection (COL-1). */
@OptIn(ExperimentalCoroutinesApi::class)
class NewCollectionViewModelTest {
    private val expenses = FakeExpenseRepository()
    private val collections = FakeCollectionRepository(expenses)
    private val stored = StoredCollections(collections, StoredExpenses(expenses))
    private val drafts = SavedStateHandle()
    private var ids = 0

    /** Runs the ViewModel's coroutines on test time. Throws no exceptions. */
    @Before
    fun setMain() = Dispatchers.setMain(StandardTestDispatcher())

    /** Restores the main dispatcher. Throws no exceptions. */
    @After
    fun resetMain() = Dispatchers.resetMain()

    /**
     * Creates the ViewModel with IDs that count up.
     *
     * Throws no exceptions.
     *
     * @return it.
     */
    private fun model() = NewCollectionViewModel(collections, drafts) { "id-${++ids}" }

    /** The name is stored without the spaces around it. Throws no exceptions. */
    @Test
    fun col1CreatesWithTheTrimmedName() = runTest {
        val model = model()
        model.type("  Made-up trip ")

        model.save()
        assertTrue(model.state.saving)
        model.type("ignored while saving")
        advanceUntilIdle()

        assertEquals("id-1", model.state.created)
        assertEquals("Made-up trip", stored.names["id-1"])
    }

    /** A blank name cannot be saved, and a long one is cut at 50 characters. Throws no exceptions. */
    @Test
    fun col1KeepsTheNameInItsLimits() = runTest {
        val model = model()
        model.type("   ")
        assertFalse(model.state.canSave)
        model.save()
        advanceUntilIdle()
        assertTrue(stored.names.isEmpty())

        model.type("\uD83E\uDEA8".repeat(51))

        assertEquals(50, model.state.name.codePointCount(0, model.state.name.length))
    }

    /**
     * A name that another collection has is said, and the button is off until it changes.
     *
     * Throws no exceptions.
     */
    @Test
    fun col1RefusesAUsedName() = runTest {
        stored.put("Made-up trip")
        val model = model()
        model.type("made-up TRIP")

        model.save()
        advanceUntilIdle()

        assertEquals(NameProblem.Used("made-up TRIP"), model.state.problem)
        assertFalse(model.state.canSave)
        model.type("made-up TRIP 2")
        assertNull(model.state.problem)
        assertTrue(model.state.canSave)
    }

    /** The limit of collections and a refused name are said. Throws no exceptions. */
    @Test
    fun col1SaysWhyTheServerRefused() = runTest {
        val model = model()
        model.type("Made-up trip")
        collections.onCreate = { _, _ -> ApiResult.Failure(ApiFailure.CollectionLimit) }
        model.save()
        advanceUntilIdle()
        assertEquals(NameProblem.Limit, model.state.problem)

        collections.onCreate = { _, _ ->
            ApiResult.Failure(ApiFailure.InvalidCollection(mapOf("name" to "Made-up reason.")))
        }
        model.save()
        advanceUntilIdle()

        assertEquals(NameProblem.Refused("Made-up reason."), model.state.problem)
    }

    /**
     * After a lost answer a second try sends the same ID, so that one collection is created.
     *
     * Throws no exceptions.
     */
    @Test
    fun aRetryAfterALostAnswerCreatesOne() = runTest {
        stored.answersToLose = 1
        val model = model()
        model.type("Made-up trip")
        model.save()
        advanceUntilIdle()
        assertEquals(NameProblem.Failed(ApiFailure.NoConnection), model.state.problem)

        model.save()
        advanceUntilIdle()

        assertEquals(listOf("id-1"), stored.names.keys.toList())
        assertEquals("id-1", model.state.created)
    }

    /**
     * If the name was changed after the lost answer, the stored collection gets the new name.
     *
     * Throws no exceptions.
     */
    @Test
    fun aNameChangedAfterALostAnswerRenamesTheStoredOne() = runTest {
        stored.answersToLose = 1
        val model = model()
        model.type("Made-up trip")
        model.save()
        advanceUntilIdle()

        model.type("Made-up journey")
        model.save()
        advanceUntilIdle()

        assertEquals(mapOf("id-1" to "Made-up journey"), stored.names.toMap())
        assertEquals("id-1", model.state.created)
    }

    /** An ID that is another user's is not used again. Throws no exceptions. */
    @Test
    fun aTakenIdOfAnotherUserIsReplaced() = runTest {
        val model = model()
        model.type("Made-up trip")
        val creates = collections.onCreate
        collections.onCreate = { _, _ -> ApiResult.Failure(ApiFailure.CollectionIdConflict) }
        model.save()
        advanceUntilIdle()

        collections.onCreate = creates
        model.save()
        advanceUntilIdle()

        assertEquals("id-2", model.state.created)
    }

    /** The typed name is there again after the process ended. Throws no exceptions. */
    @Test
    fun keepsTheTypedName() = runTest {
        model().type("Made-up trip")

        assertEquals("Made-up trip", model().state.name)
    }
}
