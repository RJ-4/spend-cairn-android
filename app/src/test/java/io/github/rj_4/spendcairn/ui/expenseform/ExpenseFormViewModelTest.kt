package io.github.rj_4.spendcairn.ui.expenseform

import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.AmountProblem
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.CollectionRef
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakePaymentModeStore
import io.github.rj_4.spendcairn.data.MovableClock
import io.github.rj_4.spendcairn.data.PaymentMode
import io.github.rj_4.spendcairn.data.RepaymentStatus
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Half past midnight of 28 December in India, while it is still 27 December in UTC. */
private val NOW: Instant = Instant.parse("2026-12-27T19:00:00Z")

/** The date in India at [NOW]. */
private val TODAY: LocalDate = LocalDate.of(2026, 12, 28)

/**
 * A value that the form refuses.
 *
 * @property field where the message belongs.
 * @property problem what is said.
 * @property edit what the user does to a valid form.
 */
private class Invalid(
    val field: Field,
    val problem: FieldProblem,
    val edit: ExpenseDraft.() -> ExpenseDraft,
)

/** Tests the form for a new expense: its values, its checks and saving it. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseFormViewModelTest {
    private val expenses = FakeExpenseRepository()
    private val server = StoredExpenses(expenses)
    private val collections = FakeCollectionRepository(expenses)
    private val storedCollections = StoredCollections(collections, server)
    private val saved = SavedStateHandle()
    private val modes = FakePaymentModeStore()
    private val clock = MovableClock(NOW)

    /** Runs the ViewModel's coroutines on the test's clock. Throws no exceptions. */
    @Before
    fun useTestDispatcher() = Dispatchers.setMain(StandardTestDispatcher())

    /** Gives the main dispatcher back. Throws no exceptions. */
    @After
    fun resetDispatcher() = Dispatchers.resetMain()

    /**
     * Opens a form with the fakes.
     *
     * Throws no exceptions.
     *
     * @param state the saved state, empty for a form that was not open before.
     * @return the ViewModel.
     */
    private fun form(state: SavedStateHandle = saved) =
        ExpenseFormViewModel(expenses, collections, state, modes, clock)

    /**
     * Types the two required values.
     *
     * Throws no exceptions.
     *
     * @param bill the bill amount.
     * @param description the description.
     */
    private fun ExpenseFormViewModel.type(bill: String = "500", description: String = "Made-up lunch") =
        change { it.copy(bill = bill, description = description) }

    /**
     * Taps "Save" and lets the call end.
     *
     * Throws no exceptions.
     *
     * @param form the form.
     */
    private fun TestScope.save(form: ExpenseFormViewModel) {
        form.save()
        advanceUntilIdle()
    }

    /**
     * EXP-1, MON-2: the typed values are sent, for today in India and paid in full.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-1 a normal expense is sent with today in India`() = runTest {
        val form = form()
        form.type(bill = " 1,250.5 ", description = "  Made-up lunch  ")

        save(form)

        val sent = server.added.single()
        assertEquals(TODAY, sent.date)
        assertEquals("Made-up lunch", sent.description)
        assertEquals(BigDecimal("1250.5"), sent.billAmount)
        assertEquals(BigDecimal("1250.5"), sent.paidAmount)
        assertEquals(BigDecimal.ZERO, sent.expectedBackAmount)
        assertNull(sent.repaymentStatus)
        assertNull(sent.notes)
        assertEquals(PaymentMode.UPI, sent.paymentMode)
        assertTrue(form.state.saved)
    }

    /**
     * EXP-1: no day after today in India can be chosen, and none before 1900.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-1 a future date cannot be chosen`() {
        assertTrue(canChoose(TODAY, TODAY))
        assertTrue(canChoose(LocalDate.of(1900, 1, 1), TODAY))
        assertFalse(canChoose(TODAY.plusDays(1), TODAY))
        assertFalse(canChoose(LocalDate.of(1899, 12, 31), TODAY))
    }

    /**
     * EXP-2: UPI the first time, then the mode of the last expense that was saved.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-2 the last saved payment mode is preselected`() = runTest {
        val first = form()
        assertEquals(PaymentMode.UPI, first.state.draft.mode)
        first.type()
        first.change { it.copy(mode = PaymentMode.CASH) }
        save(first)

        val next = form(SavedStateHandle())

        assertEquals(PaymentMode.CASH, next.state.draft.mode)
    }

    /**
     * EXP-2: a mode that was chosen but never saved is not remembered.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-2 a mode of an unsaved expense is not remembered`() {
        val form = form()
        form.change { it.copy(mode = PaymentMode.CASH) }
        form.discard()

        assertEquals(PaymentMode.UPI, modes.mode)
    }

    /**
     * EXP-3: a new form starts with the further parts collapsed.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-3 the further parts start collapsed`() {
        assertFalse(form().state.draft.expanded)
    }

    /**
     * EXP-4: the amount paid follows the bill until the user types another one.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-4 the amount paid follows the bill until it is changed`() {
        val form = form()
        form.change { it.copy(bill = "500") }
        assertEquals("500", form.state.draft.paidText)

        form.change { it.copy(paid = "450") }
        form.change { it.copy(bill = "600") }

        assertEquals("450", form.state.draft.paidText)
    }

    /**
     * MON-2, MON-3: more than the bill can be paid, as with a card surcharge, and all of it can be
     * expected back.
     *
     * @throws AssertionError if the form refuses it or sends other amounts.
     */
    @Test
    fun `MON-2 MON-3 an amount paid above the bill is sent`() = runTest {
        val form = form()
        form.type(bill = "500")

        form.change { it.copy(expanded = true, paid = "510", expectedBack = "510") }

        assertEquals(BigDecimal.ZERO, form.state.draft.myExpense())
        save(form)
        val sent = server.added.single()
        assertEquals(BigDecimal("500"), sent.billAmount)
        assertEquals(BigDecimal("510"), sent.paidAmount)
        assertEquals(BigDecimal("510"), sent.expectedBackAmount)
        assertTrue(form.state.saved)
    }

    /**
     * MON-2: the amount paid can be the largest amount, whatever the bill is.
     *
     * @throws AssertionError if it is refused.
     */
    @Test
    fun `MON-2 the largest amount can be paid on a small bill`() = runTest {
        val form = form()
        form.type(bill = "1")

        form.change { it.copy(paid = "100000000") }
        save(form)

        assertEquals(BigDecimal("100000000"), server.added.single().paidAmount)
    }

    /**
     * EXP-5: each invalid value is named at its field, and nothing is sent. The messages change as
     * the values are corrected.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-5 invalid values are said at their fields and nothing is sent`() = runTest {
        val cases = listOf(
            Invalid(Field.BILL, FieldProblem.BillMissing) { copy(bill = "") },
            Invalid(Field.BILL, FieldProblem.BillZero) { copy(bill = "0") },
            Invalid(Field.BILL, FieldProblem.NotAllowed(AmountProblem.TOO_MANY_DECIMALS)) {
                copy(bill = "5.005")
            },
            Invalid(Field.BILL, FieldProblem.NotAllowed(AmountProblem.TOO_LARGE)) {
                copy(bill = "100000001")
            },
            Invalid(Field.PAID, FieldProblem.PaidMissing) { copy(paid = "") },
            Invalid(Field.PAID, FieldProblem.NotAllowed(AmountProblem.TOO_LARGE)) {
                copy(paid = "100000001")
            },
            Invalid(Field.EXPECTED_BACK, FieldProblem.ExpectedAbovePaid(BigDecimal("500"))) {
                copy(expectedBack = "501")
            },
            Invalid(Field.EXPECTED_BACK, FieldProblem.NotAllowed(AmountProblem.NOT_AN_AMOUNT)) {
                copy(expectedBack = "-1")
            },
            Invalid(Field.DESCRIPTION, FieldProblem.DescriptionMissing) { copy(description = "  ") },
            Invalid(Field.DESCRIPTION, FieldProblem.DescriptionTooLong) {
                copy(description = "a".repeat(201))
            },
            Invalid(Field.NOTES, FieldProblem.NotesTooLong) { copy(notes = "a".repeat(1001)) },
        )
        cases.forEach { case ->
            val form = form(SavedStateHandle())
            form.type()
            form.change(case.edit)
            assertEquals(emptyMap<Field, FieldProblem>(), form.state.problems)

            save(form)

            assertEquals(mapOf(case.field to case.problem), form.state.problems)
        }
        assertEquals(0, server.added.size)
    }

    /**
     * EXP-1, EXP-3: the longest texts count in code points, so an emoji counts once.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-1 the longest texts are accepted`() = runTest {
        val form = form()
        form.type(description = "\uD83C\uDF5B".repeat(200))
        form.change { it.copy(notes = "\uD83C\uDF5B".repeat(1000)) }

        save(form)

        assertTrue(form.state.saved)
    }

    /**
     * EXP-5: the server's message is shown at its field until that field changes.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-5 the server's messages are shown at their fields`() = runTest {
        expenses.onAdd = {
            ApiResult.Failure(
                ApiFailure.InvalidExpense(
                    mapOf("paidAmount" to "Made-up paid.", "description" to "Made-up words."),
                ),
            )
        }
        val form = form()
        form.type()

        save(form)

        assertEquals(FieldProblem.Server("Made-up paid."), form.state.problems[Field.PAID])
        assertTrue(form.state.draft.expanded)
        assertNull(form.state.problem)

        form.change { it.copy(description = "Other words") }

        assertEquals(setOf(Field.PAID), form.state.problems.keys)
    }

    /**
     * EXP-5: a refusal that names no field of the form is still said.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-5 a refusal without a field of the form is still said`() = runTest {
        expenses.onAdd = {
            ApiResult.Failure(ApiFailure.InvalidExpense(mapOf("id" to "Made-up.")))
        }
        val form = form()
        form.type()

        save(form)

        assertEquals(SaveProblem.OTHER, form.state.problem)
    }

    /**
     * MON-4, MON-5: what is expected back is pending at first, and lowers the own expense.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `MON-4 a shared expense is sent as pending`() = runTest {
        val form = form()
        form.type(bill = "3000")
        assertFalse(form.state.draft.shared)

        form.change { it.copy(expanded = true, expectedBack = "2000") }

        assertTrue(form.state.draft.shared)
        assertEquals(BigDecimal("1000"), form.state.draft.myExpense())
        save(form)
        val sent = server.added.single()
        assertEquals(BigDecimal("2000"), sent.expectedBackAmount)
        assertEquals(RepaymentStatus.PENDING, sent.repaymentStatus)
    }

    /**
     * MON-5: money that will not come back counts as the user's own expense.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `MON-5 not coming back counts as own expense`() {
        val form = form()
        form.type(bill = "3000")

        form.change { it.copy(expectedBack = "2000", status = RepaymentStatus.NOT_COMING_BACK) }

        assertEquals(BigDecimal("3000"), form.state.draft.myExpense())
    }

    /**
     * MON-5: no result is shown while an amount is wrong.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `MON-5 there is no own expense while an amount is wrong`() {
        val form = form()
        form.type(bill = "500")

        form.change { it.copy(expectedBack = "501") }

        assertNull(form.state.draft.myExpense())
    }

    /**
     * MON-4: a status that was chosen is not sent when nothing is expected back.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `MON-4 no status is sent when nothing is expected back`() = runTest {
        val form = form()
        form.type()
        form.change { it.copy(expectedBack = "100", status = RepaymentStatus.RECEIVED) }
        form.change { it.copy(expectedBack = "0") }

        save(form)

        assertNull(server.added.single().repaymentStatus)
    }

    /**
     * CAT-1: a category is sent only when the user chose one.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `CAT-1 a category is sent only when it was chosen`() = runTest {
        val without = form(SavedStateHandle())
        without.type()
        save(without)
        val with = form(SavedStateHandle())
        with.type()
        with.change { it.copy(category = Category.DINING) }
        save(with)

        assertEquals(listOf(null, Category.DINING), server.added.map { it.category })
    }

    /**
     * EXP-10: a second tap while the first is being sent does nothing, and nothing changes.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-10 a double tap saves once and the form is locked`() = runTest {
        val answer = CompletableDeferred<Unit>()
        var calls = 0
        expenses.onAdd = {
            calls++
            answer.await()
            ApiResult.Failure(ApiFailure.NoConnection)
        }
        val form = form()
        form.type()

        form.save()
        form.save()
        advanceUntilIdle()
        form.change { it.copy(bill = "900") }

        assertEquals(1, calls)
        assertEquals("500", form.state.draft.bill)
        assertTrue(form.state.saving)
        answer.complete(Unit)
        advanceUntilIdle()
        assertFalse(form.state.saving)
    }

    /**
     * APP-3, EXP-10: after a lost answer the values stay, and Retry creates no second expense.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-10 retry after a lost connection sends the same expense`() = runTest {
        server.answersToLose = 1
        val form = form()
        form.type()

        save(form)

        assertEquals(SaveProblem.NO_CONNECTION, form.state.problem)
        assertEquals("500", form.state.draft.bill)
        assertEquals("Made-up lunch", form.state.draft.description)
        assertFalse(form.state.saved)

        save(form)

        assertEquals(server.added[0], server.added[1])
        assertEquals(1, server.stored.size)
        assertTrue(form.state.saved)
    }

    /**
     * EXP-10: a retry after midnight sends the day of the first try.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-10 a retry after midnight keeps the date`() = runTest {
        server.answersToLose = 1
        val form = form()
        form.type()
        save(form)

        clock.now = NOW.plusSeconds(24 * 60 * 60)
        save(form)

        assertEquals(listOf(TODAY, TODAY), server.added.map { it.date })
        assertTrue(form.state.saved)
    }

    /**
     * EXP-10, APP-3: after Android ended the process, the form is as before and keeps its ID.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-10 a recreated process keeps the ID and the typed values`() = runTest {
        server.answersToLose = 1
        val before = form()
        before.type()
        before.change { it.copy(expanded = true, notes = "Made-up note", category = Category.DINING) }
        save(before)

        // What Android hands to the new process: only the saved state.
        val handle = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) })
        val after = form(handle)

        assertEquals(before.state.draft, after.state.draft)
        save(after)
        assertEquals(server.added[0], server.added[1])
        assertEquals(1, server.stored.size)
    }

    /**
     * EXP-10: a form that the user closed leaves nothing, so the next one is a new expense.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-10 a closed form is forgotten`() {
        val first = form()
        first.type()

        first.discard()
        val next = form()

        assertEquals("", next.state.draft.bill)
        assertNotEquals(first.state.draft.id, next.state.draft.id)
    }

    /**
     * EXP-10: a saved form leaves nothing either.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-10 a saved form is forgotten`() = runTest {
        val first = form()
        first.type()
        save(first)

        assertEquals(emptySet<String>(), saved.keys())
    }

    /**
     * EXP-10, decision 0013: the first save arrived without the user knowing, then values were
     * changed. The stored expense gets the new values as an edit, so there is one expense and it
     * has what the screen shows.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-10 values changed after a lost answer are saved as an edit`() = runTest {
        server.answersToLose = 1
        val form = form()
        form.type()
        save(form)

        form.change { it.copy(bill = "550", category = Category.OTHER) }
        save(form)

        val stored = server.stored.values.single()
        assertEquals(BigDecimal("550.00"), stored.billAmount)
        assertEquals(BigDecimal("550.00"), stored.paidAmount)
        // Sent although equal to the stored default, so that it counts as the user's choice.
        assertEquals(Category.OTHER, server.edits.single().category)
        assertEquals(0, server.edits.single().version)
        assertTrue(form.state.saved)
    }

    /**
     * EXP-10: if the edit fails too, the form stays, and the next Retry completes it.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-10 a failed correction can be retried`() = runTest {
        server.answersToLose = 1
        val form = form()
        form.type()
        save(form)
        form.change { it.copy(description = "Made-up dinner") }
        server.answersToLose = 1

        save(form)

        assertEquals(SaveProblem.NO_CONNECTION, form.state.problem)
        assertFalse(form.state.saved)

        save(form)

        assertEquals("Made-up dinner", server.stored.values.single().description)
        assertTrue(form.state.saved)
    }

    /**
     * EXP-10: an ID that is taken, but not by an expense of this user, is replaced.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `EXP-10 a taken ID without an own expense gets a new ID`() = runTest {
        expenses.onAdd = { ApiResult.Failure(ApiFailure.ExpenseIdConflict) }
        val form = form()
        form.type()
        val first = form.state.draft.id

        save(form)

        assertNotEquals(first, form.state.draft.id)
        assertEquals(SaveProblem.OTHER, form.state.problem)
        assertEquals("500", form.state.draft.bill)
        assertEquals(0, server.edits.size)
    }

    /**
     * APP-3: other failures keep the values and say so, except those that end the session.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `APP-3 other failures are said unless the session takes over`() = runTest {
        val cases = mapOf(
            ApiFailure.RateLimited(30) to SaveProblem.TOO_MANY_TRIES,
            ApiFailure.Other("INTERNAL_SERVER_ERROR") to SaveProblem.OTHER,
            ApiFailure.Unauthenticated to null,
            ApiFailure.NoticeRequired to null,
            ApiFailure.UpdateRequired("2.0.0") to null,
        )
        cases.forEach { (failure, problem) ->
            expenses.onAdd = { ApiResult.Failure(failure) }
            val form = form(SavedStateHandle())
            form.type()

            save(form)

            assertEquals(failure.toString(), problem, form.state.problem)
            assertEquals("500", form.state.draft.bill)
            assertFalse(form.state.saving)
        }
    }

    /**
     * Decision 0013: a form cannot be closed while a correction after a lost answer is sent,
     * which takes an add, a view and an edit. Closing would leave the old values stored.
     *
     * @throws AssertionError if the form closes, or the correction is not stored.
     */
    @Test
    fun `EXP-10 closing during a corrected retry does not stop the correction`() = runTest {
        server.answersToLose = 1
        val form = form()
        form.type()
        save(form)
        form.change { it.copy(bill = "550") }
        val answer = CompletableDeferred<Unit>()
        val view = expenses.onGet
        expenses.onGet = { id ->
            answer.await()
            view(id)
        }
        save(form)

        assertFalse(form.discard())
        answer.complete(Unit)
        advanceUntilIdle()

        assertEquals(BigDecimal("550.00"), server.stored.values.single().billAmount)
        assertTrue(form.state.saved)
    }

    /**
     * APP-3: a form cannot be closed while it is sent, so a failed save is seen and the text is
     * still there. After it, the form closes.
     *
     * @throws AssertionError if the draft goes while the expense is sent, or the form stays after.
     */
    @Test
    fun `APP-3 a form closes only when the expense is no longer being sent`() = runTest {
        val answer = CompletableDeferred<Unit>()
        expenses.onAdd = {
            answer.await()
            ApiResult.Failure(ApiFailure.NoConnection)
        }
        val form = form()
        form.type()
        save(form)

        assertFalse(form.discard())
        assertEquals("500", form(saved).state.draft.bill)
        answer.complete(Unit)
        advanceUntilIdle()

        assertEquals(SaveProblem.NO_CONNECTION, form.state.problem)
        assertTrue(form.discard())
        assertEquals(emptySet<String>(), saved.keys())
    }

    /**
     * EXP-10: a tap that arrives after the expense is stored, before the form is gone, does not
     * bring the draft with the used ID back.
     *
     * @throws AssertionError if something is saved for the next form.
     */
    @Test
    fun `EXP-10 a change after the save leaves nothing behind`() = runTest {
        val form = form()
        form.type()
        save(form)

        form.change { it.copy(mode = PaymentMode.CASH) }
        form.chooseYesterday()

        assertEquals(emptySet<String>(), saved.keys())
        assertEquals(PaymentMode.UPI, form.state.draft.mode)
    }

    /**
     * EXP-1: "Yesterday" is the day before the day on which it is chosen, also when the form was
     * opened the day before.
     *
     * @throws AssertionError if the day is worked out from when the form was opened.
     */
    @Test
    fun `EXP-1 yesterday is the day before the day it is chosen on`() {
        val form = form()
        clock.now += Duration.ofDays(1)

        form.chooseYesterday()

        assertEquals(TODAY, form.state.draft.date)
        assertEquals(TODAY.plusDays(1), form.state.today)
    }

    /**
     * EXP-1: a form that comes back after midnight knows the new day, which the date picker needs.
     *
     * @throws AssertionError if the form keeps the old day.
     */
    @Test
    fun `EXP-1 the date is read again after midnight`() {
        val form = form()
        clock.now += Duration.ofDays(1)

        form.refreshToday()

        assertEquals(TODAY.plusDays(1), form.state.today)
        assertNull(form.state.draft.date)
    }

    /**
     * EXP-5: every refused "Save" is counted, also with the same messages, so that the screen
     * scrolls to them again. Typing and a failure without a field are not counted.
     *
     * @throws AssertionError if the count is wrong.
     */
    @Test
    fun `EXP-5 each refused save is counted and typing is not`() = runTest {
        val form = form()

        save(form)
        save(form)
        assertEquals(2, form.state.refusals)
        form.type()
        assertEquals(2, form.state.refusals)

        expenses.onAdd = {
            ApiResult.Failure(ApiFailure.InvalidExpense(mapOf("notes" to "Made-up refusal.")))
        }
        save(form)
        assertEquals(3, form.state.refusals)
        expenses.onAdd = { ApiResult.Failure(ApiFailure.NoConnection) }
        save(form)
        assertEquals(3, form.state.refusals)
    }

    /**
     * Ticks a stored collection on the form.
     *
     * Throws no exceptions.
     *
     * @param collection the collection.
     */
    private fun ExpenseFormViewModel.tick(collection: CollectionRef) =
        change { it.toggled(collection) }

    /**
     * COL-12: the ticked collections are sent with the new expense, by name.
     *
     * @throws AssertionError if other ones are sent.
     */
    @Test
    fun `COL-12 a new expense is sent with the ticked collections`() = runTest {
        val wedding = storedCollections.put("Made-up wedding")
        val car = storedCollections.put("Made-up car")
        val form = form()
        form.type()
        form.tick(wedding)
        form.tick(car)

        save(form)

        assertEquals(listOf(car.id, wedding.id), server.added.single().collectionIds)
        assertTrue(form.state.saved)
    }

    /**
     * COL-12: without a tick, also after one was taken away again, no collections are sent.
     *
     * @throws AssertionError if a list is sent.
     */
    @Test
    fun `COL-12 a new expense without collections sends none`() = runTest {
        val trip = storedCollections.put()
        val form = form()
        form.type()
        form.tick(trip)
        form.tick(trip)

        save(form)

        assertNull(server.added.single().collectionIds)
    }

    /**
     * COL-12, APP-3: after a lost answer the user takes the tick away, and the retry says so, or
     * the stored expense would stay in the collection.
     *
     * @throws AssertionError if the stored expense keeps the collection.
     */
    @Test
    fun `COL-12 a tick taken away after a lost answer is taken from the stored expense`() = runTest {
        val trip = storedCollections.put()
        val form = form()
        form.type()
        form.tick(trip)
        server.answersToLose = 1
        save(form)
        form.tick(trip)

        save(form)

        assertEquals(emptyList<String>(), server.added.last().collectionIds)
        assertTrue(server.stored.values.single().collections.isEmpty())
        assertTrue(form.state.saved)
    }

    /**
     * COL-12: a collection that was deleted meanwhile is refused. The app loads the collections,
     * drops that tick, says so and opens the details.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `COL-12 a collection deleted meanwhile is said and loses its tick`() = runTest {
        val gone = storedCollections.put("Made-up old trip")
        val kept = storedCollections.put("Made-up new trip")
        val form = form()
        form.type()
        form.tick(gone)
        form.tick(kept)
        storedCollections.names.remove(gone.id)

        save(form)

        assertEquals(FieldProblem.CollectionsGone, form.state.problems[Field.COLLECTIONS])
        assertEquals(listOf(kept), form.state.draft.collections)
        assertTrue(form.state.draft.expanded)
        assertNull(form.state.problem)

        save(form)

        assertEquals(listOf(kept.id), server.added.last().collectionIds)
        assertTrue(form.state.saved)
    }

    /**
     * COL-12, APP-3: the ticks survive the end of the process, as the typed values do.
     *
     * @throws AssertionError if they are gone.
     */
    @Test
    fun `COL-12 the ticks survive the end of the process`() = runTest {
        val trip = storedCollections.put()
        form().tick(trip)

        assertEquals(listOf(trip), form().state.draft.collections)
    }

    /**
     * COL-12: the expense is not saved while a new collection is being created, so that it is not
     * saved without it.
     *
     * @throws AssertionError if it is sent too early or without the collection.
     */
    @Test
    fun `COL-12 no save while a collection is being created`() = runTest {
        val held = CompletableDeferred<Unit>()
        val creates = collections.onCreate
        collections.onCreate = { id, name ->
            held.await()
            creates(id, name)
        }
        val form = form()
        form.type()
        form.picker.startNew()
        form.picker.type("Made-up trip")
        form.picker.create()

        save(form)
        assertTrue(server.stored.isEmpty())
        held.complete(Unit)
        advanceUntilIdle()
        save(form)

        assertEquals(
            listOf("Made-up trip"),
            server.stored.values.single().collections.map { it.name },
        )
    }
}
