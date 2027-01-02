package io.github.rj_4.spendcairn.ui.expenseform

import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.CollectionRef
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the panel of the form that ticks collections and creates one (COL-12). */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionPickerTest {
    private val expenses = FakeExpenseRepository()
    private val collections = FakeCollectionRepository(expenses)
    private val stored = StoredCollections(collections, StoredExpenses(expenses))
    private val saved = SavedStateHandle()
    private val ticked = mutableListOf<CollectionRef>()

    /**
     * Makes a panel whose calls run on the test's clock.
     *
     * Throws no exceptions.
     *
     * @return the panel.
     */
    private fun TestScope.picker() = CollectionPicker(collections, saved, this) { ticked += it }

    /**
     * Types a name for a new collection and creates it.
     *
     * Throws no exceptions.
     *
     * @param picker the panel.
     * @param name the typed name.
     */
    private fun TestScope.create(picker: CollectionPicker, name: String) {
        picker.startNew()
        picker.type(name)
        picker.create()
        advanceUntilIdle()
    }

    /**
     * COL-12: opening the panel reads the collections, and closing hides it.
     *
     * @throws AssertionError if the collections are not there.
     */
    @Test
    fun `COL-12 the panel lists the collections`() = runTest {
        stored.put("Made-up trip")
        val picker = picker()

        picker.open()
        advanceUntilIdle()

        assertTrue(picker.state.open)
        assertEquals(listOf("Made-up trip"), picker.state.collections?.map { it.name })
        picker.close()
        assertTrue(!picker.state.open)
    }

    /**
     * APP-3: collections that did not arrive can be asked for again.
     *
     * @throws AssertionError if the failure is not held or the retry does not load.
     */
    @Test
    fun `COL-12 collections that did not arrive are loaded again`() = runTest {
        stored.put()
        val list = collections.onList
        collections.onList = { _, _ -> ApiResult.Failure(ApiFailure.NoConnection) }
        val picker = picker()
        picker.open()
        advanceUntilIdle()
        assertEquals(ApiFailure.NoConnection, picker.state.loadFailure)

        collections.onList = list
        picker.retry()
        advanceUntilIdle()

        assertNull(picker.state.loadFailure)
        assertEquals(1, picker.state.collections?.size)
    }

    /**
     * COL-12: a new collection is created without its spaces around, ticked and listed first.
     *
     * @throws AssertionError if it is not.
     */
    @Test
    fun `COL-12 a new collection is created and ticked`() = runTest {
        val picker = picker()
        picker.open()
        advanceUntilIdle()

        create(picker, "  Made-up trip  ")

        assertEquals("Made-up trip", ticked.single().name)
        assertEquals(ticked.single().name, picker.state.collections?.single()?.name)
        assertNull(picker.state.new)
    }

    /**
     * COL-1: a name that another collection has is refused, and typing removes the message.
     *
     * @throws AssertionError if it is created or nothing is said.
     */
    @Test
    fun `COL-1 a name already used is said`() = runTest {
        stored.put("Made-up trip")
        val picker = picker()

        create(picker, "made-up TRIP")

        assertEquals(NameProblem.Used("made-up TRIP"), picker.state.problem)
        assertTrue(ticked.isEmpty())
        picker.type("Made-up trip 2")
        assertNull(picker.state.problem)
    }

    /**
     * COL-1: an empty name is not sent, and neither is one of more than 50 characters.
     *
     * @throws AssertionError if a create is sent.
     */
    @Test
    fun `COL-1 an empty or too long name is not sent`() = runTest {
        val picker = picker()

        create(picker, "   ")
        assertNull(picker.state.problem)
        create(picker, "x".repeat(51))

        assertEquals(NameProblem.TooLong, picker.state.problem)
        assertTrue(stored.names.isEmpty())
    }

    /**
     * APP-3: after a lost answer the same name is sent with the same ID, so one collection is
     * created. Another name gets another ID.
     *
     * @throws AssertionError if two are created or the ID does not follow the name.
     */
    @Test
    fun `COL-1 a retry after a lost answer creates one collection`() = runTest {
        val picker = picker()
        stored.answersToLose = 1
        create(picker, "Made-up trip")
        assertEquals(NameProblem.NoConnection, picker.state.problem)
        val first = picker.state.new!!.id

        picker.create()
        advanceUntilIdle()

        assertEquals(mapOf(first to "Made-up trip"), stored.names.toMap())
        assertEquals(first, ticked.single().id)
        create(picker, "Made-up wedding")
        assertEquals(2, stored.names.size)
    }

    /**
     * COL-1: each refusal of the server is said.
     *
     * @throws AssertionError if another thing is said.
     */
    @Test
    fun `COL-1 the refusals of a new name are told apart`() = runTest {
        val picker = picker()
        val cases = listOf(
            ApiFailure.CollectionLimit to NameProblem.Limit,
            ApiFailure.InvalidCollection(mapOf("name" to "No.")) to NameProblem.Server("No."),
            ApiFailure.InvalidCollection(mapOf("id" to "No.")) to NameProblem.Other,
            ApiFailure.Other(null) to NameProblem.Other,
        )
        for ((failure, problem) in cases) {
            collections.onCreate = { _, _ -> ApiResult.Failure(failure) }
            create(picker, "Made-up trip")
            assertEquals(problem, picker.state.problem)
        }
    }

    /**
     * APP-3: a typed name survives the end of the process, and "Cancel" or a closed form forgets
     * it.
     *
     * @throws AssertionError if it is kept or lost wrongly.
     */
    @Test
    fun `COL-12 a typed name is kept until it is cancelled`() = runTest {
        val picker = picker()
        picker.startNew()
        picker.type("Made-up trip")
        assertEquals("Made-up trip", picker().state.new?.text)

        picker.cancelNew()
        assertNull(picker().state.new)

        picker.startNew()
        picker.forget()
        assertNull(picker().state.new)
    }

    /**
     * APP-3: after a lost answer a corrected name renames the stored collection, so that only one
     * of the two names exists.
     *
     * @throws AssertionError if two collections exist or the corrected one is not ticked.
     */
    @Test
    fun `COL-1 a corrected name after a lost answer leaves one collection`() = runTest {
        val picker = picker()
        stored.answersToLose = 1
        create(picker, "Made-up trp")
        val id = picker.state.new!!.id

        create(picker, "Made-up trip")

        assertEquals(mapOf(id to "Made-up trip"), stored.names.toMap())
        assertEquals(CollectionRef(id, "Made-up trip"), ticked.single())
    }

    /**
     * An ID that is taken and cannot be renamed is not this user's, so the next try has another.
     *
     * @throws AssertionError if the ID stays.
     */
    @Test
    fun `COL-1 an ID that is not the user's is replaced`() = runTest {
        collections.onCreate = { _, _ -> ApiResult.Failure(ApiFailure.CollectionIdConflict) }
        collections.onRename = { _, _ -> ApiResult.Failure(ApiFailure.NotFound) }
        val picker = picker()
        picker.startNew()
        val first = picker.state.new!!.id

        create(picker, "Made-up trip")

        assertNotEquals(first, picker.state.new!!.id)
        assertEquals(NameProblem.Other, picker.state.problem)
    }
}
