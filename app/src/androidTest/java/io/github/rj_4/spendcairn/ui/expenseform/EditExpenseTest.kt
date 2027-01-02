package io.github.rj_4.spendcairn.ui.expenseform

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseEdit
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakeProfileRepository
import io.github.rj_4.spendcairn.data.PaymentMode
import io.github.rj_4.spendcairn.data.RepaymentStatus
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.data.madeUpExpense
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.collection.CollectionStep
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.listTitle
import io.github.rj_4.spendcairn.ui.noDeletion
import io.github.rj_4.spendcairn.ui.openExpenses
import io.github.rj_4.spendcairn.ui.signedin.SignedInScreen
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The row of a stored expense that opens its collapsed part. */
private const val MORE = "Amount paid, sharing and more"

/** What is said when a save finds another version. */
private const val CHANGED = "This expense was changed elsewhere"

/** The day of the stored expenses: a week ago, so that it is neither today nor yesterday. */
private val DAY = todayInIndia().minusDays(7)

/** A shared dinner, as in scenario 2 of the specification. */
private val DINNER: Expense = madeUpExpense("3f8e1c2a-0000-4000-8000-000000000002").copy(
    date = DAY,
    description = "Made-up dinner",
    notes = "Made-up note",
    billAmount = BigDecimal("3000.00"),
    paidAmount = BigDecimal("3000.00"),
    expectedBackAmount = BigDecimal("2000.00"),
    repaymentStatus = RepaymentStatus.PENDING,
    category = Category.DINING,
    version = 2,
)

/** An expense of ₹500 that was paid in full, with nothing expected back. */
private val LUNCH: Expense = madeUpExpense().copy(date = DAY)

/**
 * Tests editing and deleting: from a row of the list, through the form, to what reaches the
 * repository and back to the list. The repository is a fake that stores as the server does. No
 * keyboard opens (see [WithoutKeyboard]).
 */
class EditExpenseTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()
    private val server = StoredExpenses(expenses)
    private val drafts = SavedStateHandle()

    private val screen: @Composable () -> Unit = {
        WithoutKeyboard {
            TaxiTheme {
                SignedInScreen("Asha", expenses, FakeProfileRepository(), FakeCollectionRepository(expenses), drafts, "1.0.0", {}, noDeletion())
            }
        }
    }

    /** Stores the two expenses. Throws no exceptions. */
    @Before
    fun store() {
        server.put(DINNER)
        server.put(LUNCH)
    }

    /**
     * Shows the signed-in screen and goes from Home to the list.
     *
     * @throws AssertionError if there is no bottom bar.
     */
    private fun showList() {
        rule.setContent(screen)
        rule.openExpenses()
    }

    /**
     * Goes to the list, taps a row and waits for the expense, so that what a test changes on the
     * server afterwards is changed behind the form's back.
     *
     * @param description the description of the row.
     * @throws AssertionError if there is no such row.
     */
    private fun open(description: String = "Made-up dinner") {
        showList()
        tap(description)
        rule.waitForIdle()
    }

    /**
     * Finds a text, or a field by its name.
     *
     * Throws no exceptions.
     *
     * @param text the whole text.
     * @return the node that has it.
     */
    private fun node(text: String): SemanticsNodeInteraction = rule.onNodeWithText(text)

    /**
     * Finds a sign that has no words, by what TalkBack says.
     *
     * Throws no exceptions.
     *
     * @param description what TalkBack says.
     * @return the node that has it.
     */
    private fun sign(description: String) = rule.onNodeWithContentDescription(description)

    /**
     * Taps a text.
     *
     * @param text the whole text.
     * @throws AssertionError if it is not there.
     */
    private fun tap(text: String) {
        node(text).performClick()
    }

    /**
     * Scrolls the form to a text and taps it.
     *
     * @param text the whole text.
     * @throws AssertionError if the form has no such text.
     */
    private fun choose(text: String) {
        node(text).performScrollTo().performClick()
    }

    /**
     * Types into a field, after scrolling to it, in place of what it holds.
     *
     * @param field name of the field.
     * @param text the new text.
     * @throws AssertionError if there is no such field.
     */
    private fun type(field: String, text: String) {
        node(field).performScrollTo().performTextReplacement(text)
    }

    /**
     * Checks that the screen is closed and the list is back.
     *
     * @throws AssertionError if it is still there.
     */
    private fun assertListShows() {
        rule.waitForIdle()
        rule.onNode(listTitle).assertIsDisplayed()
        node("Edit expense").assertDoesNotExist()
    }

    /**
     * Checks a total of the list.
     *
     * @param name its name.
     * @param amount the text of the amount.
     * @throws AssertionError if the total shows something else.
     */
    private fun assertTotal(name: String, amount: String) {
        node(name).assert(hasText(amount))
    }

    /**
     * A tap on a row opens the expense with every value, under its own title. The signs have a
     * name and a role for TalkBack.
     *
     * @throws AssertionError if a value is missing.
     */
    @Test
    fun exp6_aRowOpensTheExpenseWithItsValues() {
        open()

        node("Edit expense").assertIsDisplayed()
        node("Bill amount").assertTextContains("₹3,000")
        node("Amount paid").assertTextContains("₹3,000")
        node("Expected back").assertTextContains("₹2,000")
        node("₹1,000").assertExists()
        node("Pending").assertIsSelected()
        node("Description").assertTextContains("Made-up dinner")
        val shown = DateTimeFormatter.ofPattern(
            if (DAY.year == todayInIndia().year) "d MMM" else "d MMM yyyy",
            Locale.ENGLISH,
        )
        node(DAY.format(shown)).performScrollTo().assertIsSelected()
        node("UPI").performScrollTo().assertIsSelected()
        node("Dining").assertExists()
        node("Notes").assertTextContains("Made-up note")
        node("Save changes").assertIsDisplayed()
        listOf("Back", "Delete expense").forEach {
            sign(it).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
    }

    /**
     * Every field is changed, and one edit with the version carries all of them.
     *
     * @throws AssertionError if a field is missing from the edit.
     */
    @Test
    fun exp6_everyFieldCanBeChanged() {
        open()

        type("Bill amount", "4000")
        type("Amount paid", "3500")
        type("Expected back", "2500")
        choose("Received")
        type("Description", "Made-up party")
        choose("Yesterday")
        choose("Cash")
        choose("Dining")
        choose("Travel")
        type("Notes", "Another made-up note")
        tap("Save changes")

        assertListShows()
        assertEquals(
            ExpenseEdit(
                version = 2,
                date = todayInIndia().minusDays(1),
                description = "Made-up party",
                notes = "Another made-up note",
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
     * Only the changed field is sent, so an untouched category stays the server's (CAT-1).
     *
     * @throws AssertionError if more is sent.
     */
    @Test
    fun cat1_onlyTheChangedFieldIsSent() {
        open()

        type("Description", "Made-up supper")
        tap("Save changes")

        assertListShows()
        assertEquals(ExpenseEdit(version = 2, description = "Made-up supper"), server.edits.single())
    }

    /**
     * A new bill amount does not change the amount paid. The collapsed amounts open, so that the
     * user sees it.
     *
     * @throws AssertionError if the amount paid follows or stays hidden.
     */
    @Test
    fun mon2_aNewBillKeepsTheAmountPaidAndShowsIt() {
        open("Made-up lunch")
        node("Amount paid").assertDoesNotExist()
        node(MORE).assertExists()

        type("Bill amount", "700")

        node("Amount paid").assertTextContains("₹500")
        tap("Save changes")
        assertListShows()
        assertEquals(ExpenseEdit(version = 0, billAmount = BigDecimal("700")), server.edits.single())
    }

    /**
     * A bill lowered below the stored amount paid is saved, and the amount paid stays.
     *
     * @throws AssertionError if it is refused, or the amount paid changes.
     */
    @Test
    fun mon2_aBillBelowTheAmountPaidIsSaved() {
        open("Made-up lunch")

        type("Bill amount", "50")
        node("Amount paid").assertTextContains("₹500")
        tap("Save changes")

        assertListShows()
        assertEquals(ExpenseEdit(version = 0, billAmount = BigDecimal("50")), server.edits.single())
        assertEquals(BigDecimal("500.00"), server.stored.getValue(LUNCH.id).paidAmount)
    }

    /**
     * An amount paid above the bill is saved, the list shows it, and the form opens with it.
     *
     * @throws AssertionError if it is refused, or another amount shows.
     */
    @Test
    fun mon2_anAmountPaidAboveTheBillIsSaved() {
        open("Made-up lunch")
        choose(MORE)

        type("Amount paid", "510")
        tap("Save changes")

        assertListShows()
        assertEquals(ExpenseEdit(version = 0, paidAmount = BigDecimal("510")), server.edits.single())
        assertTotal("Total paid", "₹3,510")
        tap("Made-up lunch")
        node("Bill amount").assertTextContains("₹500")
        node("Amount paid").assertTextContains("₹510")
    }

    /**
     * More than was paid cannot be expected back: it says why at the amounts, and sends nothing.
     *
     * @throws AssertionError if something is sent.
     */
    @Test
    fun mon3_exp5_anInvalidAmountSaysWhyAndSendsNothing() {
        open("Made-up lunch")
        choose(MORE)
        type("Amount paid", "510")
        type("Expected back", "511")

        tap("Save changes")

        node("Expected back cannot be more than the amount paid, ₹510.").assertIsDisplayed()
        assertEquals(0, server.edits.size)
    }

    /**
     * The repayment choice is there only while something is expected back, and saving with nothing
     * removes the status.
     *
     * @throws AssertionError if the choice shows without it, or a status stays.
     */
    @Test
    fun mon4_theRepaymentChoiceShowsOnlyWithSomethingExpectedBack() {
        open("Made-up lunch")
        choose(MORE)
        node("Has it come back?").assertDoesNotExist()

        type("Expected back", "100")
        node("Has it come back?").performScrollTo().assertIsDisplayed()
        node("Pending").assertIsSelected()
        type("Expected back", "")

        node("Has it come back?").assertDoesNotExist()
        node("Pending").assertDoesNotExist()
    }

    /**
     * With nothing expected back any more, the list shows nothing pending.
     *
     * @throws AssertionError if the status stays.
     */
    @Test
    fun mon4_clearingTheExpectedBackRemovesTheStatus() {
        open()
        type("Expected back", "")

        tap("Save changes")

        assertListShows()
        assertEquals(null, server.stored.getValue(DINNER.id).repaymentStatus)
        assertTotal("Pending back", "₹0")
    }

    /**
     * The list and its totals change right after saving.
     *
     * @throws AssertionError if the old values stay.
     */
    @Test
    fun exp9_theListAndItsTotalsChangeRightAfterSaving() {
        showList()
        assertTotal("My expenses", "₹1,500")
        assertTotal("Pending back", "₹2,000")

        tap("Made-up dinner")
        type("Description", "Made-up supper")
        choose("Received")
        type("Bill amount", "4000")
        type("Amount paid", "4000")
        tap("Save changes")

        assertListShows()
        node("Made-up supper").assertIsDisplayed()
        node("Made-up dinner").assertDoesNotExist()
        assertTotal("My expenses", "₹2,500")
        assertTotal("Total paid", "₹4,500")
        assertTotal("Pending back", "₹0")
    }

    /**
     * A change elsewhere refuses the save, says that the changes are not saved, and shows the
     * latest version when asked (EXP-7).
     *
     * @throws AssertionError if the other change is lost or not shown.
     */
    @Test
    fun exp7_aChangeElsewhereShowsTheLatestVersion() {
        open()
        server.changeElsewhere(DINNER.id) { copy(description = "Changed on another phone") }
        type("Description", "Made-up supper")

        tap("Save changes")

        node(CHANGED).assertIsDisplayed()
        node("Your changes were not saved. Load the latest version, then edit it again.")
            .assertIsDisplayed()
        tap("Show latest version")
        node(CHANGED).assertDoesNotExist()
        node("Description").assertTextContains("Changed on another phone")
        node("Bill amount").assertIsDisplayed()
        assertEquals("Changed on another phone", server.stored.getValue(DINNER.id).description)

        type("Description", "Made-up supper")
        tap("Save changes")
        assertListShows()
        assertEquals("Made-up supper", server.stored.getValue(DINNER.id).description)
    }

    /**
     * A save of an expense that was deleted elsewhere says that the changes are not saved.
     *
     * @throws AssertionError if the screen closes without a word.
     */
    @Test
    fun exp7_aSaveOfAnExpenseDeletedElsewhereSaysSo() {
        open()
        server.stored.remove(DINNER.id)
        type("Description", "Made-up supper")

        tap("Save changes")

        node("This expense was deleted").assertIsDisplayed()
        node("It was deleted elsewhere, so your changes were not saved.").assertIsDisplayed()
        tap("Back to the list")
        assertListShows()
        node("Made-up dinner").assertDoesNotExist()
    }

    /**
     * The bin asks first, naming the expense, and "Keep it" deletes nothing.
     *
     * @throws AssertionError if the expense is deleted or the question differs.
     */
    @Test
    fun exp8_deletingAsksFirstAndKeepItKeeps() {
        open()

        sign("Delete expense").performClick()

        node("Delete this expense?").assertIsDisplayed()
        // The date does not break over two lines: its spaces are no-break spaces.
        val day = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).format(DAY)
            .replace(' ', '\u00A0')
        node("Made-up dinner, ₹3,000, $day. This is permanent.").assertIsDisplayed()
        tap("Keep it")
        node("Delete this expense?").assertDoesNotExist()
        node("Edit expense").assertIsDisplayed()
        assertEquals(0, server.deletes.size)
    }

    /**
     * The bin takes the cursor out of its field, so that "Keep it" does not bring the keyboard
     * back over the form.
     *
     * @throws AssertionError if the field keeps the cursor.
     */
    @Test
    fun exp8_theQuestionBeforeDeletingLeavesNoFieldWithTheCursor() {
        open()
        type("Description", "Made-up supper")
        node("Description").assertIsFocused()

        sign("Delete expense").performClick()
        tap("Keep it")

        node("Description").assertIsNotFocused()
    }

    /**
     * A confirmed delete removes the expense from the list and its totals at once (EXP-9).
     *
     * @throws AssertionError if it stays.
     */
    @Test
    fun exp8_exp9_aDeletedExpenseLeavesTheListAndTotals() {
        open()

        sign("Delete expense").performClick()
        tap("Delete")

        assertListShows()
        node("Made-up dinner").assertDoesNotExist()
        assertTotal("My expenses", "₹500")
        assertTotal("Total paid", "₹500")
        assertEquals(listOf(DINNER.id), server.deletes)
    }

    /**
     * Without a connection the delete says so in the question, and can be tried again.
     *
     * @throws AssertionError if the screen closes or cannot try again.
     */
    @Test
    fun app3_aDeleteWithoutAConnectionCanBeTriedAgain() {
        val delete = expenses.onDelete
        expenses.onDelete = { ApiResult.Failure(ApiFailure.NoConnection) }
        open()
        sign("Delete expense").performClick()

        tap("Delete")

        node("Not deleted. There is no connection.").assertIsDisplayed()
        node("Delete this expense?").assertIsDisplayed()
        expenses.onDelete = delete
        tap("Retry")
        assertListShows()
        assertEquals(listOf(DINNER.id), server.deletes)
    }

    /**
     * Without a connection the changes stay on screen, and "Retry" saves them.
     *
     * @throws AssertionError if text is lost.
     */
    @Test
    fun app3_withoutAConnectionTheChangesStayAndRetrySaves() {
        val edit = expenses.onEdit
        expenses.onEdit = { _, _ -> ApiResult.Failure(ApiFailure.NoConnection) }
        open()
        type("Description", "Made-up supper")

        tap("Save changes")

        node("Not saved. There is no connection.").assertIsDisplayed()
        node("Description").assertTextContains("Made-up supper")
        node("Save changes").assertDoesNotExist()
        expenses.onEdit = edit
        tap("Retry")
        assertListShows()
        assertEquals("Made-up supper", server.stored.getValue(DINNER.id).description)
    }

    /**
     * What is typed after a save whose answer was lost is saved by "Retry", without a word about
     * a change elsewhere (APP-3).
     *
     * @throws AssertionError if the dialog shows or a value is lost.
     */
    @Test
    fun app3_whatIsTypedAfterALostAnswerIsSavedByRetry() {
        open()
        type("Description", "Made-up supper")
        server.answersToLose = 1
        tap("Save changes")
        rule.waitForIdle()
        type("Notes", "A later made-up note")

        tap("Retry")

        assertListShows()
        node(CHANGED).assertDoesNotExist()
        val stored = server.stored.getValue(DINNER.id)
        assertEquals("Made-up supper", stored.description)
        assertEquals("A later made-up note", stored.notes)
    }

    /**
     * An expense that does not arrive says why, and Retry loads it.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun app3_anExpenseThatDoesNotLoadOffersRetry() {
        val read = expenses.onGet
        expenses.onGet = { ApiResult.Failure(ApiFailure.NoConnection) }
        open()
        node("No connection").assertIsDisplayed()
        node("Save changes").assertDoesNotExist()

        expenses.onGet = read
        tap("Retry")

        node("Description").assertTextContains("Made-up dinner")
    }

    /**
     * Back leaves the expense unchanged.
     *
     * @throws AssertionError if something is sent.
     */
    @Test
    fun exp6_backLeavesTheExpenseAsItWas() {
        open()
        type("Description", "Made-up supper")

        sign("Back").performClick()

        assertListShows()
        node("Made-up dinner").assertIsDisplayed()
        assertEquals(0, server.edits.size)
        // Nothing that was typed is left, only which screens are shown and the session's ID.
        assertEquals(
            setOf(
                "tab", "profileOpen", "session", "expensesTab",
                "collectionOpen", "collectionStep", "collectionCreated",
            ),
            drafts.keys(),
        )
        // The ones of the collections say that none is open.
        assertEquals(null, drafts.get<String>("collectionOpen"))
        assertEquals(CollectionStep.VIEW, drafts.get<CollectionStep>("collectionStep"))
        assertEquals(null, drafts.get<String>("collectionCreated"))
    }

    /**
     * While the changes are sent, neither the arrow nor the back button closes the screen.
     *
     * @throws AssertionError if it closes.
     */
    @Test
    fun app3_theScreenCannotBeClosedWhileItSaves() {
        val answer = CompletableDeferred<Unit>()
        expenses.onEdit = { _, _ ->
            answer.await()
            ApiResult.Failure(ApiFailure.NoConnection)
        }
        open()
        type("Description", "Made-up supper")
        tap("Save changes")
        node("Saving").assertIsNotEnabled()

        sign("Back").assertIsNotEnabled()
        sign("Delete expense").assertIsNotEnabled()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        node("Saving").assertIsDisplayed()
        answer.complete(Unit)

        node("Description").assertTextContains("Made-up supper")
    }

    /**
     * The changes stay when the screen is made again, as when the phone is turned.
     *
     * @throws AssertionError if they are lost.
     */
    @Test
    fun app3_changesStayWhenTheScreenIsTurned() {
        open()
        type("Description", "Made-up supper")
        rule.waitForIdle()

        rule.activityRule.scenario.recreate()
        rule.activityRule.scenario.onActivity { it.setContent(content = screen) }

        node("Description").assertTextContains("Made-up supper")
    }
}
