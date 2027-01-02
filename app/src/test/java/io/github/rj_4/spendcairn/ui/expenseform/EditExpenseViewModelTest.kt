package io.github.rj_4.spendcairn.ui.expenseform

import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.CollectionRef
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseEdit
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.MovableClock
import io.github.rj_4.spendcairn.data.PaymentMode
import io.github.rj_4.spendcairn.data.RepaymentStatus
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.data.madeUpExpense
import java.math.BigDecimal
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ID of the stored expense of these tests. */
private const val ID = "3f8e1c2a-0000-4000-8000-000000000001"

/** Noon of 28 December in India. */
private val NOW: Instant = Instant.parse("2026-12-28T06:30:00Z")

/** A shared dinner, as in scenario 2 of the specification. */
private val DINNER: Expense = madeUpExpense(ID).copy(
    description = "Made-up dinner",
    billAmount = BigDecimal("3000.00"),
    paidAmount = BigDecimal("3000.00"),
    expectedBackAmount = BigDecimal("2000.00"),
    repaymentStatus = RepaymentStatus.PENDING,
    category = Category.DINING,
    version = 2,
)

/** Tests the form of a stored expense: opening, editing and deleting it. */
@OptIn(ExperimentalCoroutinesApi::class)
class EditExpenseViewModelTest {
    private val expenses = FakeExpenseRepository()
    private val server = StoredExpenses(expenses)
    private val collections = FakeCollectionRepository(expenses)
    private val storedCollections = StoredCollections(collections, server)
    private val saved = SavedStateHandle()

    /** Runs the ViewModel's coroutines on the test's clock. Throws no exceptions. */
    @Before
    fun useTestDispatcher() = Dispatchers.setMain(StandardTestDispatcher())

    /** Gives the main dispatcher back. Throws no exceptions. */
    @After
    fun resetDispatcher() = Dispatchers.resetMain()

    /**
     * Opens a stored expense and lets it load.
     *
     * Throws no exceptions.
     *
     * @param expense what is stored under [ID] before.
     * @return the ViewModel.
     */
    private fun TestScope.open(expense: Expense? = DINNER): EditExpenseViewModel {
        if (expense != null && expense.id !in server.stored) server.put(expense)
        val viewModel = EditExpenseViewModel(ID, expenses, collections, saved, MovableClock(NOW))
        advanceUntilIdle()
        return viewModel
    }

    /**
     * The state of a loaded form.
     *
     * @return the state.
     * @throws ClassCastException if the form is not shown.
     */
    private fun EditExpenseViewModel.shown() = state as EditState.Open

    /**
     * Saves and lets the calls end.
     *
     * Throws no exceptions.
     *
     * @param viewModel the form.
     */
    private fun TestScope.save(viewModel: EditExpenseViewModel) {
        viewModel.save()
        advanceUntilIdle()
    }

    /**
     * Saves with a request that does not reach the server, so that nothing is stored.
     *
     * Throws no exceptions.
     *
     * @param viewModel the form.
     */
    private fun TestScope.saveThatNeverArrives(viewModel: EditExpenseViewModel) {
        val store = expenses.onEdit
        expenses.onEdit = { _, _ -> ApiResult.Failure(ApiFailure.NoConnection) }
        save(viewModel)
        expenses.onEdit = store
    }

    /**
     * Saves with a request that the server stores, but whose answer is lost.
     *
     * Throws no exceptions.
     *
     * @param viewModel the form.
     */
    private fun TestScope.saveWhoseAnswerIsLost(viewModel: EditExpenseViewModel) {
        server.answersToLose = 1
        save(viewModel)
    }

    /**
     * Confirms the delete and lets the call end.
     *
     * Throws no exceptions.
     *
     * @param viewModel the form.
     */
    private fun TestScope.delete(viewModel: EditExpenseViewModel) {
        viewModel.delete()
        advanceUntilIdle()
    }

    /**
     * EXP-6: the form holds every value of the expense, written as a person types it.
     *
     * @throws AssertionError if a value differs.
     */
    @Test
    fun `EXP-6 the form holds the stored values`() = runTest {
        val notes = "Made-up note"
        val form = open(DINNER.copy(billAmount = BigDecimal("3000.50"), notes = notes))

        val draft = form.shown().form.draft
        assertEquals("3000.50", draft.bill)
        assertEquals("3000", draft.paid)
        assertEquals("2000", draft.expectedBack)
        assertEquals(RepaymentStatus.PENDING, draft.status)
        assertEquals("Made-up dinner", draft.description)
        assertEquals(LocalDate.of(2026, 12, 21), draft.date)
        assertEquals(PaymentMode.UPI, draft.mode)
        assertEquals(Category.DINING, draft.category)
        assertEquals(notes, draft.notes)
        assertTrue(draft.expanded)
    }

    /**
     * EXP-3: a plain expense starts with the further parts collapsed, and one with notes, a
     * discount or something expected back with them open.
     *
     * @throws AssertionError if the parts are wrong.
     */
    @Test
    fun `EXP-3 the parts of a stored expense are open only when they hold something`() {
        val plain = madeUpExpense()

        assertFalse(plain.toDraft().expanded)
        assertEquals("", plain.toDraft().expectedBack)
        assertTrue(plain.copy(notes = "Made-up note").toDraft().expanded)
        assertTrue(plain.copy(paidAmount = BigDecimal("450.00")).toDraft().expanded)
        assertTrue(DINNER.toDraft().expanded)
    }

    /**
     * EXP-6: only what the user changed is sent, with the version of the opened expense.
     *
     * @throws AssertionError if more or less is sent.
     */
    @Test
    fun `EXP-6 only the changed fields are sent with the version`() = runTest {
        val form = open()
        form.change { it.copy(description = "  Made-up supper ") }

        save(form)

        assertEquals(ExpenseEdit(version = 2, description = "Made-up supper"), server.edits.single())
        assertEquals(EditState.Done, form.state)
    }

    /**
     * EXP-6: every field can be changed, and all changes are in one edit.
     *
     * @throws AssertionError if a field is missing.
     */
    @Test
    fun `EXP-6 every field can be changed`() = runTest {
        val form = open()
        form.change {
            it.copy(
                bill = "4000",
                paid = "3500",
                expectedBack = "2500",
                status = RepaymentStatus.RECEIVED,
                description = "Made-up party",
                date = LocalDate.of(2026, 12, 20),
                mode = PaymentMode.CASH,
                category = Category.TRAVEL,
                notes = "Made-up note",
            )
        }

        save(form)

        assertEquals(
            ExpenseEdit(
                version = 2,
                date = LocalDate.of(2026, 12, 20),
                description = "Made-up party",
                notes = "Made-up note",
                paymentMode = PaymentMode.CASH,
                billAmount = BigDecimal("4000"),
                paidAmount = BigDecimal("3500"),
                expectedBackAmount = BigDecimal("2500"),
                repaymentStatus = RepaymentStatus.RECEIVED,
                category = Category.TRAVEL,
            ),
            server.edits.single(),
        )
    }

    /**
     * CAT-1: a category that the user chose and then set back is not sent.
     *
     * @throws AssertionError if it is sent.
     */
    @Test
    fun `CAT-1 a category is sent only when it was changed`() = runTest {
        val form = open()
        form.change { it.copy(category = Category.TRAVEL) }
        form.change { it.copy(category = Category.DINING, description = "Made-up supper") }

        save(form)

        assertNull(server.edits.single().category)
    }

    /**
     * CAT-1: a category that the server set later, without a new version, is no difference. So
     * an own save whose answer was lost still counts as saved.
     *
     * @throws AssertionError if the user is told that the changes are not saved.
     */
    @Test
    fun `CAT-1 a category that the server set meanwhile is no change elsewhere`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        server.answersToLose = 1
        save(form)
        server.put(server.stored.getValue(ID).copy(category = Category.TRAVEL))

        save(form)

        assertEquals(EditState.Done, form.state)
    }

    /**
     * MON-2: a new bill amount does not change the amount paid, and the amounts are opened so
     * that the user sees it.
     *
     * @throws AssertionError if the amount paid follows, or stays hidden.
     */
    @Test
    fun `MON-2 a new bill keeps the amount paid and shows it`() = runTest {
        val form = open(madeUpExpense())
        assertFalse(form.shown().form.draft.expanded)

        form.change { it.copy(bill = "700") }
        assertTrue(form.shown().form.draft.expanded)
        assertEquals("500", form.shown().form.draft.paidText)
        save(form)

        assertEquals(ExpenseEdit(version = 0, billAmount = BigDecimal("700")), server.edits.single())
        assertEquals(BigDecimal("500.00"), server.stored.getValue(ID).paidAmount)
    }

    /**
     * MON-2: a bill below the stored amount paid is saved, and the amount paid stays.
     *
     * @throws AssertionError if it is refused, or the amount paid changes.
     */
    @Test
    fun `MON-2 a bill below the stored amount paid is saved`() = runTest {
        val form = open(madeUpExpense())
        form.change { it.copy(bill = "50") }
        assertTrue(form.shown().form.draft.expanded)

        save(form)

        assertEquals(ExpenseEdit(version = 0, billAmount = BigDecimal("50")), server.edits.single())
        assertEquals(BigDecimal("500.00"), server.stored.getValue(ID).paidAmount)
        assertEquals(EditState.Done, form.state)
    }

    /**
     * MON-2: a stored expense can get an amount paid above its bill, and it opens with it.
     *
     * @throws AssertionError if it is refused, or the form shows another amount.
     */
    @Test
    fun `MON-2 an amount paid above the bill can be saved and opened`() = runTest {
        val form = open(madeUpExpense())
        form.change { it.copy(expanded = true, paid = "510") }

        save(form)

        assertEquals(ExpenseEdit(version = 0, paidAmount = BigDecimal("510")), server.edits.single())
        val draft = server.stored.getValue(ID).toDraft()
        assertEquals("500", draft.bill)
        assertEquals("510", draft.paid)
        assertTrue(draft.expanded)
    }

    /**
     * MON-3: expected back is limited to the amount paid, also when that is above the bill.
     *
     * @throws AssertionError if more than was paid is sent.
     */
    @Test
    fun `MON-3 expected back stays limited to an amount paid above the bill`() = runTest {
        val form = open(madeUpExpense().copy(paidAmount = BigDecimal("510.00")))
        form.change { it.copy(expectedBack = "511") }

        save(form)

        assertEquals(
            FieldProblem.ExpectedAbovePaid(BigDecimal("510")),
            form.shown().form.problems[Field.EXPECTED_BACK],
        )
        assertEquals(emptyList<ExpenseEdit>(), server.edits)
    }

    /**
     * MON-4: nothing expected back removes the status, and none is sent.
     *
     * @throws AssertionError if a status is sent or stays.
     */
    @Test
    fun `MON-4 nothing expected back sends no status`() = runTest {
        val form = open()
        form.change { it.copy(expectedBack = "") }
        assertFalse(form.shown().form.draft.shared)

        save(form)

        assertEquals(
            ExpenseEdit(version = 2, expectedBackAmount = BigDecimal.ZERO),
            server.edits.single(),
        )
        assertNull(server.stored.getValue(ID).repaymentStatus)
    }

    /**
     * An unchanged expense is not sent, and the screen closes.
     *
     * @throws AssertionError if something is sent.
     */
    @Test
    fun `EXP-6 saving an unchanged expense sends nothing`() = runTest {
        val form = open()

        save(form)

        assertEquals(emptyList<ExpenseEdit>(), server.edits)
        assertEquals(EditState.Done, form.state)
    }

    /**
     * EXP-7: a change elsewhere refuses the save. The latest version is shown when the user asks
     * for it, and can then be edited.
     *
     * @throws AssertionError if the other change is overwritten or not shown.
     */
    @Test
    fun `EXP-7 a change elsewhere is shown and not overwritten`() = runTest {
        val form = open()
        server.changeElsewhere(ID) { copy(description = "Changed on another phone") }
        form.change { it.copy(description = "Made-up supper") }

        save(form)

        val dialog = form.shown().dialog as EditDialog.ChangedElsewhere
        assertEquals("Changed on another phone", dialog.latest.description)
        // The changes are still there until the user has read the message.
        assertEquals("Made-up supper", form.shown().form.draft.description)
        assertFalse(form.shown().form.saving)
        form.change { it.copy(description = "Too late") }
        assertEquals("Made-up supper", form.shown().form.draft.description)

        form.showLatest()

        assertNull(form.shown().dialog)
        assertEquals("Changed on another phone", form.shown().form.draft.description)
        assertEquals(emptySet<String>(), saved.keys())
        form.change { it.copy(description = "Made-up supper") }
        save(form)
        assertEquals(3, server.edits.last().version)
        assertEquals("Made-up supper", server.stored.getValue(ID).description)
    }

    /**
     * EXP-7: a save that was stored but whose answer was lost is refused when sent again. The
     * stored expense has the values of the form, so it counts as saved.
     *
     * @throws AssertionError if the user is told that the changes are not saved.
     */
    @Test
    fun `EXP-7 an own save whose answer was lost is no change elsewhere`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        server.answersToLose = 1
        save(form)
        assertEquals(SaveProblem.NO_CONNECTION, form.shown().form.problem)

        save(form)

        assertEquals(EditState.Done, form.state)
        assertEquals(3, server.stored.getValue(ID).version)
    }

    /**
     * APP-3: what the user typed after a lost answer is not dropped. The own stored save is no
     * change elsewhere, so the rest is saved on top of it.
     *
     * @throws AssertionError if the user is told that the changes are not saved, or one is lost.
     */
    @Test
    fun `APP-3 what is typed after a lost answer is saved with the next try`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        saveWhoseAnswerIsLost(form)
        form.change { it.copy(notes = "Made-up note", bill = "3200") }

        save(form)

        assertEquals(EditState.Done, form.state)
        assertEquals(
            ExpenseEdit(version = 3, notes = "Made-up note", billAmount = BigDecimal("3200")),
            server.edits.last(),
        )
        val stored = server.stored.getValue(ID)
        assertEquals("Made-up supper", stored.description)
        assertEquals("Made-up note", stored.notes)
        assertEquals(BigDecimal("3200.00"), stored.billAmount)
        assertEquals(BigDecimal("3000.00"), stored.paidAmount)
    }

    /**
     * The form is not treated as unchanged after a lost answer: a value that the user set back is
     * saved over the own earlier save.
     *
     * @throws AssertionError if the earlier value stays stored.
     */
    @Test
    fun `EXP-7 a value set back after a lost answer is saved`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        saveWhoseAnswerIsLost(form)

        form.change { it.copy(description = "Made-up dinner") }
        save(form)

        assertEquals(EditState.Done, form.state)
        assertEquals("Made-up dinner", server.stored.getValue(ID).description)
    }

    /**
     * The same for the category, which is otherwise sent only when it differs.
     *
     * @throws AssertionError if the earlier category stays stored.
     */
    @Test
    fun `EXP-7 a category set back after a lost answer is saved`() = runTest {
        val form = open()
        form.change { it.copy(category = Category.TRAVEL) }
        saveWhoseAnswerIsLost(form)

        form.change { it.copy(category = Category.DINING) }
        save(form)

        assertEquals(EditState.Done, form.state)
        assertEquals(Category.DINING, server.edits.last().category)
        assertEquals(Category.DINING, server.stored.getValue(ID).category)
    }

    /**
     * CAT-1: a correction on top of the own save leaves a category that the user never chose as
     * the server set it.
     *
     * @throws AssertionError if the old category is sent back.
     */
    @Test
    fun `CAT-1 a correction after a lost answer keeps the server's category`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        saveWhoseAnswerIsLost(form)
        server.put(server.stored.getValue(ID).copy(category = Category.TRAVEL))
        form.change { it.copy(notes = "Made-up note") }

        save(form)

        assertEquals(EditState.Done, form.state)
        assertNull(server.edits.last().category)
        assertEquals(Category.TRAVEL, server.stored.getValue(ID).category)
        assertEquals("Made-up note", server.stored.getValue(ID).notes)
    }

    /**
     * APP-3: any earlier save can be the stored one, not only the last that was sent.
     *
     * @throws AssertionError if the own save is taken for a change elsewhere.
     */
    @Test
    fun `APP-3 an own save is found also behind a later try that never arrived`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        saveWhoseAnswerIsLost(form)
        form.change { it.copy(description = "Made-up feast") }
        saveThatNeverArrives(form)
        form.change { it.copy(description = "Made-up party") }

        save(form)

        assertEquals(EditState.Done, form.state)
        assertEquals("Made-up party", server.stored.getValue(ID).description)
    }

    /**
     * APP-3: when the answer of the correction is lost too, or it does not arrive, the typed
     * values stay and the next try saves them. The form stays where the user scrolled to.
     *
     * @throws AssertionError if a value is lost or the form starts at the top again.
     */
    @Test
    fun `APP-3 a correction that fails too can be tried again`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        saveWhoseAnswerIsLost(form)
        form.change { it.copy(notes = "Made-up note") }

        saveWhoseAnswerIsLost(form)

        assertEquals(SaveProblem.NO_CONNECTION, form.shown().form.problem)
        assertEquals("Made-up note", form.shown().form.draft.notes)
        assertEquals(3, form.shown().original.version)
        assertEquals(2, form.shown().filledFrom)
        form.change { it.copy(bill = "3200") }
        save(form)
        assertEquals(EditState.Done, form.state)
        val stored = server.stored.getValue(ID)
        assertEquals("Made-up supper", stored.description)
        assertEquals("Made-up note", stored.notes)
        assertEquals(BigDecimal("3200.00"), stored.billAmount)
    }

    /**
     * APP-3: the saves that may be stored are kept over the end of the process.
     *
     * @throws AssertionError if the own save is taken for a change elsewhere afterwards.
     */
    @Test
    fun `APP-3 a correction after a lost answer survives the end of the process`() = runTest {
        val first = open()
        first.change { it.copy(description = "Made-up supper") }
        saveWhoseAnswerIsLost(first)
        first.change { it.copy(notes = "Made-up note") }

        val again = open()
        save(again)

        assertEquals(EditState.Done, again.state)
        assertEquals("Made-up supper", server.stored.getValue(ID).description)
        assertEquals("Made-up note", server.stored.getValue(ID).notes)
    }

    /**
     * EXP-7: a lost answer does not hide a real change elsewhere.
     *
     * @throws AssertionError if the other change is overwritten.
     */
    @Test
    fun `EXP-7 a change elsewhere after a lost answer is still shown`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        saveWhoseAnswerIsLost(form)
        server.changeElsewhere(ID) { copy(notes = "Changed on another phone") }
        form.change { it.copy(bill = "3200") }

        save(form)

        val dialog = form.shown().dialog as EditDialog.ChangedElsewhere
        assertEquals("Changed on another phone", dialog.latest.notes)
        assertEquals("3200", form.shown().form.draft.bill)
        assertEquals("Changed on another phone", server.stored.getValue(ID).notes)
        assertEquals(BigDecimal("3000.00"), server.stored.getValue(ID).billAmount)
    }

    /**
     * EXP-7: the same when only the category was changed elsewhere after the own save, so that
     * the stored expense still has every other value of that save.
     *
     * @throws AssertionError if the other category is overwritten.
     */
    @Test
    fun `EXP-7 a category changed elsewhere after the own save is not overwritten`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        saveWhoseAnswerIsLost(form)
        server.changeElsewhere(ID) { copy(category = Category.HEALTH) }
        form.change { it.copy(category = Category.TRAVEL) }

        save(form)

        assertTrue(form.shown().dialog is EditDialog.ChangedElsewhere)
        assertEquals(Category.HEALTH, server.stored.getValue(ID).category)
    }

    /**
     * EXP-7: the refused save is not taken for an own stored one, also when it sent no category
     * and another phone changed just that.
     *
     * @throws AssertionError if the other category is overwritten.
     */
    @Test
    fun `EXP-7 a refused save does not count as stored`() = runTest {
        val form = open()
        form.change { it.copy(category = Category.TRAVEL) }
        saveThatNeverArrives(form)
        server.changeElsewhere(ID) { copy(category = Category.HEALTH) }
        form.change { it.copy(category = Category.DINING) }

        save(form)

        assertTrue(form.shown().dialog is EditDialog.ChangedElsewhere)
        assertEquals(Category.HEALTH, server.stored.getValue(ID).category)
    }

    /**
     * EXP-7: when the latest version cannot be read, the changes stay and can be tried again.
     *
     * @throws AssertionError if they are lost.
     */
    @Test
    fun `APP-3 a conflict without a connection keeps the changes`() = runTest {
        val form = open()
        server.changeElsewhere(ID) { copy(description = "Changed on another phone") }
        form.change { it.copy(description = "Made-up supper") }
        val read = expenses.onGet
        expenses.onGet = { ApiResult.Failure(ApiFailure.NoConnection) }

        save(form)

        assertEquals(SaveProblem.NO_CONNECTION, form.shown().form.problem)
        assertEquals("Made-up supper", form.shown().form.draft.description)

        expenses.onGet = read
        save(form)
        assertTrue(form.shown().dialog is EditDialog.ChangedElsewhere)
    }

    /**
     * A save of an expense that was deleted elsewhere says that the changes are not saved.
     *
     * @throws AssertionError if nothing is said.
     */
    @Test
    fun `EXP-7 a save of an expense deleted elsewhere says so`() = runTest {
        val form = open()
        form.change { it.copy(description = "Made-up supper") }
        server.stored.clear()

        save(form)

        assertEquals(EditDialog.DeletedElsewhere, form.shown().dialog)
        assertTrue(form.discard())
    }

    /**
     * The same, when it is deleted between the refused save and the read.
     *
     * @throws AssertionError if nothing is said.
     */
    @Test
    fun `EXP-7 an expense deleted during a conflict says so`() = runTest {
        val form = open()
        server.changeElsewhere(ID) { copy(description = "Changed on another phone") }
        form.change { it.copy(description = "Made-up supper") }
        expenses.onGet = { ApiResult.Failure(ApiFailure.NotFound) }

        save(form)

        assertEquals(EditDialog.DeletedElsewhere, form.shown().dialog)
    }

    /**
     * APP-3: without a connection the changes stay, and the same edit can be sent again.
     *
     * @throws AssertionError if text is lost or nothing is sent again.
     */
    @Test
    fun `APP-3 a failed save keeps the changes`() = runTest {
        val form = open()
        val store = expenses.onEdit
        expenses.onEdit = { _, _ -> ApiResult.Failure(ApiFailure.NoConnection) }
        form.change { it.copy(description = "Made-up supper") }

        save(form)

        assertEquals(SaveProblem.NO_CONNECTION, form.shown().form.problem)
        assertEquals("Made-up supper", form.shown().form.draft.description)

        expenses.onEdit = store
        save(form)
        assertEquals(EditState.Done, form.state)
        assertEquals("Made-up supper", server.stored.getValue(ID).description)
    }

    /**
     * EXP-5: what the server says about a field is shown there.
     *
     * @throws AssertionError if the message is missing.
     */
    @Test
    fun `EXP-5 the server's message goes to its field`() = runTest {
        val form = open()
        expenses.onEdit = { _, _ ->
            ApiResult.Failure(ApiFailure.InvalidExpense(mapOf("date" to "Made-up refusal.")))
        }
        form.change { it.copy(description = "Made-up supper") }

        save(form)

        assertEquals(
            FieldProblem.Server("Made-up refusal."),
            form.shown().form.problems[Field.DATE],
        )
        assertNull(form.shown().form.problem)
    }

    /**
     * EXP-1: "Yesterday" is the day before today in India, and a new day is read on return.
     *
     * @throws AssertionError if another day is chosen.
     */
    @Test
    fun `EXP-1 yesterday and today count from the date in India`() = runTest {
        server.put(DINNER)
        val clock = MovableClock(NOW)
        val form = EditExpenseViewModel(ID, expenses, collections, saved, clock)
        advanceUntilIdle()

        form.chooseYesterday()
        assertEquals(LocalDate.of(2026, 12, 27), form.shown().form.draft.date)

        clock.now = Instant.parse("2026-12-29T06:30:00Z")
        form.refreshToday()
        assertEquals(LocalDate.of(2026, 12, 29), form.shown().form.today)
    }

    /**
     * A double tap on "Save" sends one edit, and the screen cannot be closed while it runs.
     *
     * @throws AssertionError if two are sent or the screen may close.
     */
    @Test
    fun `APP-3 the screen cannot be closed while it saves`() = runTest {
        val answer = CompletableDeferred<Unit>()
        var calls = 0
        val form = open()
        expenses.onEdit = { _, _ ->
            calls++
            answer.await()
            ApiResult.Failure(ApiFailure.NoConnection)
        }
        form.change { it.copy(description = "Made-up supper") }

        form.save()
        form.save()
        advanceUntilIdle()
        form.askToDelete()

        assertFalse(form.discard())
        assertNull(form.shown().dialog)
        assertEquals(1, calls)
        answer.complete(Unit)
        advanceUntilIdle()
        assertTrue(form.discard())
    }

    /**
     * APP-3: the changes are there again after Android ended the process, and they still start
     * from the version that the user saw.
     *
     * @throws AssertionError if they are lost, or the newer version is overwritten.
     */
    @Test
    fun `APP-3 changes survive the end of the process`() = runTest {
        open().change { it.copy(description = "Made-up supper") }
        server.changeElsewhere(ID) { copy(notes = "Changed on another phone") }

        val again = open()

        assertEquals("Made-up supper", again.shown().form.draft.description)
        save(again)
        assertEquals(2, server.edits.single().version)
        assertTrue(again.shown().dialog is EditDialog.ChangedElsewhere)
    }

    /**
     * A form that was not changed is read from the server again, and so is one that was closed.
     *
     * @throws AssertionError if old values are kept.
     */
    @Test
    fun `APP-4 an unchanged or closed form keeps nothing`() = runTest {
        val form = open()
        assertEquals(emptySet<String>(), saved.keys())
        form.change { it.copy(description = "Made-up supper") }
        form.change { it.copy(description = "Made-up dinner") }
        assertEquals(emptySet<String>(), saved.keys())
        form.change { it.copy(description = "Made-up supper") }

        form.discard()

        assertEquals(emptySet<String>(), saved.keys())
        assertEquals("Made-up dinner", open().shown().form.draft.description)
    }

    /**
     * EXP-8: the delete is asked first. "Keep it" sends nothing.
     *
     * @throws AssertionError if the expense is deleted without the answer.
     */
    @Test
    fun `EXP-8 nothing is deleted without a confirmation`() = runTest {
        val form = open()
        delete(form)
        assertEquals(emptyList<String>(), server.deletes)

        form.askToDelete()
        assertEquals(EditDialog.ConfirmDelete(), form.shown().dialog)
        form.keepExpense()
        delete(form)

        assertNull(form.shown().dialog)
        assertEquals(emptyList<String>(), server.deletes)
    }

    /**
     * EXP-8: a confirmed delete removes the expense and closes the screen.
     *
     * @throws AssertionError if it stays.
     */
    @Test
    fun `EXP-8 a confirmed delete removes the expense`() = runTest {
        val form = open()
        form.askToDelete()

        delete(form)

        assertEquals(EditState.Done, form.state)
        assertTrue(server.stored.isEmpty())
    }

    /**
     * EXP-8: one that is already gone is no error.
     *
     * @throws AssertionError if a failure is shown.
     */
    @Test
    fun `EXP-8 deleting a gone expense closes the screen`() = runTest {
        val form = open()
        server.stored.clear()
        form.askToDelete()

        delete(form)

        assertEquals(EditState.Done, form.state)
    }

    /**
     * APP-3: a delete without a connection says so and can be tried again. While it runs, neither
     * the question nor the screen can be closed.
     *
     * @throws AssertionError if it closes or cannot be repeated.
     */
    @Test
    fun `APP-3 a failed delete can be tried again`() = runTest {
        val answer = CompletableDeferred<Unit>()
        var calls = 0
        val form = open()
        expenses.onDelete = {
            calls++
            answer.await()
            ApiResult.Failure(ApiFailure.NoConnection)
        }
        form.askToDelete()

        form.delete()
        form.delete()
        advanceUntilIdle()
        form.keepExpense()

        assertEquals(EditDialog.ConfirmDelete(deleting = true), form.shown().dialog)
        assertFalse(form.discard())
        assertEquals(1, calls)
        answer.complete(Unit)
        advanceUntilIdle()
        assertEquals(
            EditDialog.ConfirmDelete(failure = ApiFailure.NoConnection),
            form.shown().dialog,
        )

        expenses.onDelete = { ApiResult.Success(Unit) }
        delete(form)
        assertEquals(EditState.Done, form.state)
    }

    /**
     * An expense that is gone when it is opened closes the screen without an error.
     *
     * @throws AssertionError if an error is shown.
     */
    @Test
    fun `EXP-8 opening a gone expense closes the screen`() = runTest {
        assertEquals(EditState.Done, open(expense = null).state)
    }

    /**
     * APP-3: an expense that cannot be loaded says why, and Retry loads it.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun `APP-3 loading can be tried again`() = runTest {
        val read = expenses.onGet
        expenses.onGet = { ApiResult.Failure(ApiFailure.NoConnection) }
        val form = open()
        assertEquals(EditState.NotLoaded(ApiFailure.NoConnection), form.state)
        form.save()
        form.askToDelete()
        form.showLatest()
        form.refreshToday()
        assertTrue(form.discard())

        expenses.onGet = read
        form.load()
        assertEquals(EditState.Loading, form.state)
        advanceUntilIdle()

        assertEquals("Made-up dinner", form.shown().form.draft.description)
    }

    /**
     * Ticks a stored collection on the form, or takes the tick away.
     *
     * Throws no exceptions.
     *
     * @param collection the collection.
     */
    private fun EditExpenseViewModel.tick(collection: CollectionRef) =
        change { it.toggled(collection) }

    /**
     * The collections of the stored expense.
     *
     * @return their IDs.
     * @throws NoSuchElementException if the expense is not stored.
     */
    private fun storedIds() = server.stored.getValue(ID).collections.map { it.id }

    /**
     * COL-12: the collections are sent only when the ticks changed.
     *
     * @throws AssertionError if an edit holds them without a change, or not with one.
     */
    @Test
    fun `COL-12 an edit sends the collections only when they changed`() = runTest {
        server.put(DINNER)
        val trip = storedCollections.put(expenseIds = arrayOf(ID))
        val other = storedCollections.put("Made-up other trip")
        val first = open()
        first.tick(trip)
        first.tick(trip)
        first.change { it.copy(description = "Made-up supper") }

        save(first)

        assertNull(server.edits.single().collectionIds)
        val second = open()
        second.tick(trip)
        second.tick(other)

        save(second)

        assertEquals(listOf(other.id), server.edits.last().collectionIds)
        assertEquals(EditState.Done, second.state)
    }

    /**
     * COL-12, APP-3: an edit of the collections whose answer was lost is found stored.
     *
     * @throws AssertionError if the user is told of a change elsewhere.
     */
    @Test
    fun `COL-12 a lost answer of a change to the collections closes the form`() = runTest {
        val trip = storedCollections.put()
        val form = open()
        form.tick(trip)
        saveWhoseAnswerIsLost(form)

        save(form)

        assertEquals(EditState.Done, form.state)
        assertEquals(listOf(trip.id), storedIds())
    }

    /**
     * COL-12, APP-3: ticks taken away after a lost answer are saved over the own earlier save.
     *
     * @throws AssertionError if the stored expense keeps the collection.
     */
    @Test
    fun `COL-12 a tick taken away after a lost answer is saved too`() = runTest {
        val trip = storedCollections.put()
        val form = open()
        form.tick(trip)
        saveWhoseAnswerIsLost(form)
        form.tick(trip)

        save(form)

        assertEquals(EditState.Done, form.state)
        assertTrue(storedIds().isEmpty())
    }

    /**
     * COL-12, APP-3: a later change of another field keeps the collections of the own earlier
     * save.
     *
     * @throws AssertionError if the collection or the new description is not stored.
     */
    @Test
    fun `COL-12 a later change is saved on top of a lost change to the collections`() = runTest {
        val trip = storedCollections.put()
        val form = open()
        form.tick(trip)
        saveWhoseAnswerIsLost(form)
        form.change { it.copy(description = "Made-up supper") }

        save(form)

        assertEquals(EditState.Done, form.state)
        assertEquals(listOf(trip.id), storedIds())
        assertEquals("Made-up supper", server.stored.getValue(ID).description)
    }

    /**
     * COL-12: a collection that was deleted meanwhile is refused. The app loads the collections,
     * drops that tick and says so.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `COL-12 a collection deleted before the edit is said and loses its tick`() = runTest {
        val gone = storedCollections.put()
        val form = open()
        form.tick(gone)
        storedCollections.names.remove(gone.id)

        save(form)

        val shown = form.shown().form
        assertEquals(FieldProblem.CollectionsGone, shown.problems[Field.COLLECTIONS])
        assertTrue(shown.draft.collections.isEmpty())
        assertTrue(shown.draft.expanded)
    }

    /**
     * COL-12: the expense is not saved while a new collection is being created, so that it is not
     * saved without it.
     *
     * @throws AssertionError if the screen closes early or the collection is not saved.
     */
    @Test
    fun `COL-12 no save while a collection is being created`() = runTest {
        val held = CompletableDeferred<Unit>()
        val creates = collections.onCreate
        collections.onCreate = { id, name ->
            held.await()
            creates(id, name)
        }
        val viewModel = open()
        viewModel.picker.startNew()
        viewModel.picker.type("Made-up trip")
        viewModel.picker.create()

        save(viewModel)
        assertTrue(viewModel.state is EditState.Open)
        held.complete(Unit)
        advanceUntilIdle()
        save(viewModel)

        assertEquals(EditState.Done, viewModel.state)
        assertEquals(
            listOf("Made-up trip"),
            server.stored.getValue(ID).collections.map { it.name },
        )
    }

    /**
     * COL-12: the delete question does not open while a new collection is being created, so that
     * its tick is not dropped.
     *
     * @throws AssertionError if the question opens or the tick is missing.
     */
    @Test
    fun `COL-12 no delete question while a collection is being created`() = runTest {
        val held = CompletableDeferred<Unit>()
        val creates = collections.onCreate
        collections.onCreate = { id, name ->
            held.await()
            creates(id, name)
        }
        val viewModel = open()
        viewModel.picker.startNew()
        viewModel.picker.type("Made-up trip")
        viewModel.picker.create()

        viewModel.askToDelete()
        assertNull(viewModel.shown().dialog)
        held.complete(Unit)
        advanceUntilIdle()

        assertEquals(
            listOf("Made-up trip"),
            viewModel.shown().form.draft.collections.map { it.name },
        )
    }
}
