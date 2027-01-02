package io.github.rj_4.spendcairn.ui.expenseform

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakePaymentModeStore
import io.github.rj_4.spendcairn.data.FakeProfileRepository
import io.github.rj_4.spendcairn.data.MovableClock
import io.github.rj_4.spendcairn.data.PaymentMode
import io.github.rj_4.spendcairn.data.RepaymentStatus
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.collection.CollectionStep
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.listTitle
import io.github.rj_4.spendcairn.ui.noDeletion
import io.github.rj_4.spendcairn.ui.openExpenses
import io.github.rj_4.spendcairn.ui.signedin.SignedInScreen
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The row that opens the collapsed part of the form. */
private const val MORE = "Amount paid, sharing, category and more"

/**
 * Tests adding an expense: from the add button of the list, through the form, to what
 * reaches the repository. The repository is a fake that stores as the server does. No keyboard
 * opens (see [WithoutKeyboard]).
 */
class AddExpenseTest {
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

    /** Forgets the payment mode that an earlier test saved. Throws no exceptions. */
    @Before
    fun forgetPaymentMode() {
        InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("expense_form", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    /**
     * Shows the form on a short screen, so that not all of it is seen at once. The system's bars
     * take no room from it, so what is seen does not depend on the phone.
     *
     * Throws no exceptions.
     */
    private fun openShortForm() {
        rule.setContent {
            Box(Modifier.height(480.dp).consumeWindowInsets(WindowInsets.safeDrawing)) { screen() }
        }
        rule.openExpenses()
        tapAdd()
    }

    /**
     * Shows the form by itself, with a clock that the test moves. It is 28 December in India.
     *
     * Throws no exceptions.
     *
     * @return the clock.
     */
    private fun openFormWithClock(): MovableClock {
        val clock = MovableClock(Instant.parse("2026-12-28T06:00:00Z"))
        val modes = FakePaymentModeStore()
        rule.setContent {
            WithoutKeyboard {
                TaxiTheme {
                    AddExpenseRoute(
                        expenses,
                        FakeCollectionRepository(expenses),
                        drafts,
                        modes,
                        onClose = {},
                        clock = clock,
                    )
                }
            }
        }
        return clock
    }

    /** Shows the signed-in screen, goes to the list and opens the form. Throws no exceptions. */
    private fun openForm() {
        rule.setContent(screen)
        rule.openExpenses()
        tapAdd()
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
     * Taps a text.
     *
     * @param text the whole text.
     * @throws AssertionError if it is not there.
     */
    private fun tap(text: String) {
        node(text).performClick()
    }

    /**
     * Taps the add button of the list, which has a sign and no words.
     *
     * @throws AssertionError if it is not there.
     */
    private fun tapAdd() {
        rule.onNodeWithContentDescription("Add expense").performClick()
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
     * Types the two required values.
     *
     * @param bill the bill amount.
     * @throws AssertionError if a field is missing.
     */
    private fun typeExpense(bill: String = "180") {
        node("Bill amount").performTextInput(bill)
        type("Description", "Made-up auto ride")
    }

    /**
     * Checks that the form is closed and the list is back.
     *
     * @throws AssertionError if the form is still there.
     */
    private fun assertFormClosed() {
        rule.waitForIdle()
        rule.onNode(listTitle).assertIsDisplayed()
    }

    /**
     * A new form starts in the bill amount and the keyboard's "Next" goes to the description, so
     * that an expense is added with few taps.
     *
     * @throws AssertionError if the cursor is elsewhere.
     */
    @Test
    fun exp11_theCursorStartsInTheBillAndNextGoesToTheDescription() {
        openForm()

        node("Bill amount").assertIsFocused().performImeAction()

        node("Description").assertIsFocused()
    }

    /**
     * A normal expense: the two values, with today, UPI and paid in full, then the form closes.
     *
     * @throws AssertionError if something else is stored or the form stays.
     */
    @Test
    fun exp1_aNormalExpenseIsStoredAndTheFormCloses() {
        openForm()
        node("Today").assertIsSelected()
        node("UPI").assertIsSelected()
        typeExpense()

        tap("Save expense")

        assertFormClosed()
        val stored = server.stored.values.single()
        assertEquals("Made-up auto ride", stored.description)
        assertEquals(BigDecimal("180.00"), stored.paidAmount)
        assertEquals(PaymentMode.UPI, stored.paymentMode)
        assertEquals(todayInIndia(), stored.date)
        assertNull(server.added.single().category)
    }

    /**
     * A shared expense: the collapsed part is opened, the own expense and the repayment choice
     * show, and both reach the repository.
     *
     * @throws AssertionError if the parts do not show or other values are sent.
     */
    @Test
    fun mon4_aSharedExpenseShowsTheOwnExpenseAndAsksAboutRepayment() {
        openForm()
        typeExpense("3000")
        node("Expected back").assertDoesNotExist()
        node("Has it come back?").assertDoesNotExist()

        node(MORE).performScrollTo().performClick()
        node("Amount paid").assertTextContains("₹3,000")
        type("Expected back", "2000")

        node("₹1,000").assertExists()
        node("Pending").performScrollTo().assertIsSelected()
        node("Received").performScrollTo().performClick().assertIsSelected()
        tap("Save expense")

        assertFormClosed()
        val sent = server.added.single()
        assertEquals(BigDecimal("2000"), sent.expectedBackAmount)
        assertEquals(RepaymentStatus.RECEIVED, sent.repaymentStatus)
    }

    /**
     * The paid amount follows the bill until it is changed.
     *
     * @throws AssertionError if it follows too long or not at all.
     */
    @Test
    fun exp4_theAmountPaidFollowsTheBillUntilItIsChanged() {
        openForm()
        typeExpense("500")
        node(MORE).performScrollTo().performClick()

        type("Bill amount", "600")
        node("Amount paid").assertTextContains("₹600")
        type("Amount paid", "450")
        type("Bill amount", "700")

        node("Amount paid").assertTextContains("₹450")
    }

    /**
     * A card surcharge: the amount paid is above the bill. The form's preview and the list show
     * what was paid, and so does the form that opens it again.
     *
     * @throws AssertionError if it is refused, or another amount shows.
     */
    @Test
    fun mon2_mon3_anAmountPaidAboveTheBillIsAdded() {
        openForm()
        typeExpense("500")
        node(MORE).performScrollTo().performClick()

        type("Amount paid", "510")
        type("Expected back", "20")

        node("Bill amount").assertTextContains("₹500")
        node("₹490").assertExists()
        tap("Save expense")

        assertFormClosed()
        val stored = server.stored.values.single()
        assertEquals(BigDecimal("500.00"), stored.billAmount)
        assertEquals(BigDecimal("510.00"), stored.paidAmount)
        assertEquals(BigDecimal("490.00"), stored.myExpenseAmount)
        node("of ₹510").assertExists()
        tap("Made-up auto ride")
        node("Amount paid").assertTextContains("₹510")
    }

    /**
     * The server's message about the amount paid is shown, also for one above the bill.
     *
     * @throws AssertionError if the message is not seen.
     */
    @Test
    fun exp5_theServersMessageAboutTheAmountPaidIsShown() {
        expenses.onAdd = {
            ApiResult.Failure(
                ApiFailure.InvalidExpense(mapOf("paidAmount" to "Made-up refusal.")),
            )
        }
        openForm()
        typeExpense("500")
        node(MORE).performScrollTo().performClick()
        type("Amount paid", "510")

        tap("Save expense")

        node("Made-up refusal.").assertIsDisplayed()
        node("Amount paid").assertTextContains("₹510")
    }

    /**
     * An invalid expense: the message is seen next to the amounts without scrolling to it,
     * nothing is sent, and after the correction it is saved.
     *
     * @throws AssertionError if the message is missing or something is sent.
     */
    @Test
    fun exp5_anInvalidExpenseSaysWhyAndSendsNothing() {
        openForm()
        typeExpense("500")
        node(MORE).performScrollTo().performClick()
        type("Expected back", "600")

        tap("Save expense")

        val message = "Expected back cannot be more than the amount paid, ₹500."
        node(message).assertIsDisplayed()
        assertEquals(0, server.added.size)

        type("Expected back", "500")
        node(message).assertDoesNotExist()
        tap("Save expense")
        assertFormClosed()
    }

    /**
     * Saving an empty form names both required fields.
     *
     * @throws AssertionError if a message is missing.
     */
    @Test
    fun exp5_anEmptyFormNamesTheRequiredFields() {
        openForm()

        tap("Save expense")

        node("Enter the bill amount.").assertIsDisplayed()
        node("Enter a description.").assertExists()
        assertEquals(0, server.added.size)
    }

    /**
     * What the server says about a field is shown there, also for a collapsed one.
     *
     * @throws AssertionError if the message is not seen.
     */
    @Test
    fun exp5_theServersMessageIsShownAtItsField() {
        expenses.onAdd = {
            ApiResult.Failure(ApiFailure.InvalidExpense(mapOf("notes" to "Made-up refusal.")))
        }
        openForm()
        typeExpense()

        tap("Save expense")

        node("Made-up refusal.").assertIsDisplayed()
        node("Notes").assertExists()
        node("Save expense").assertExists()
    }

    /**
     * The answer of the first try is lost: the screen says so, the text stays, "Save" becomes
     * "Retry", and the retry creates no second expense.
     *
     * @throws AssertionError if text is lost, or there is not exactly one expense.
     */
    @Test
    fun app3_afterALostConnectionTheTextStaysAndRetryCreatesOneExpense() {
        server.answersToLose = 1
        openForm()
        typeExpense()

        tap("Save expense")

        node("Not saved. There is no connection.").assertIsDisplayed()
        node("What you typed stays here while the app is open.").assertIsDisplayed()
        node("Bill amount").assertTextContains("₹180")
        node("Description").assertTextContains("Made-up auto ride")
        node("Save expense").assertDoesNotExist()

        tap("Retry")

        assertFormClosed()
        assertEquals(1, server.stored.size)
        assertEquals(server.added[0], server.added[1])
    }

    /**
     * The amount is corrected after a lost answer: the one expense gets the corrected value.
     *
     * @throws AssertionError if there are two expenses, or the old value stays.
     */
    @Test
    fun exp10_aCorrectionAfterALostAnswerChangesTheOneExpense() {
        server.answersToLose = 1
        openForm()
        typeExpense()
        tap("Save expense")

        type("Bill amount", "200")
        tap("Retry")

        assertFormClosed()
        assertEquals(BigDecimal("200.00"), server.stored.values.single().billAmount)
    }

    /**
     * A double tap on "Save" sends one expense.
     *
     * @throws AssertionError if two are sent.
     */
    @Test
    fun exp10_aDoubleTapSavesOnce() {
        val answer = CompletableDeferred<Unit>()
        var calls = 0
        expenses.onAdd = {
            calls++
            answer.await()
            ApiResult.Failure(ApiFailure.NoConnection)
        }
        openForm()
        typeExpense()

        node("Save expense").performTouchInput { doubleClick() }

        node("Saving").assertIsNotEnabled()
        assertEquals(1, calls)
        answer.complete(Unit)
    }

    /**
     * The category is chosen in a sheet with all 13, and sent.
     *
     * @throws AssertionError if one is missing or the choice is not sent.
     */
    @Test
    fun cat1_theCategoryIsChosenFromTheSheet() {
        openForm()
        typeExpense()
        node(MORE).performScrollTo().performClick()

        node("Not chosen").performScrollTo().performClick()
        listOf("Groceries", "Bills & recharges", "Insurance", "Education", "Other").forEach {
            node(it).assertExists()
        }
        rule.onNode(isSelectableWithText("Dining")).assertIsNotSelected()
        node("Dining").performScrollTo().performClick()
        node("Dining").assertExists()
        tap("Save expense")

        assertFormClosed()
        assertEquals(Category.DINING, server.added.single().category)
    }

    /**
     * Education can be chosen for a new expense, and is sent.
     *
     * @throws AssertionError if it is missing or another category is sent.
     */
    @Test
    fun cat1_educationCanBeChosen() {
        openForm()
        typeExpense()
        node(MORE).performScrollTo().performClick()

        node("Not chosen").performScrollTo().performClick()
        node("Education").performScrollTo().performClick()
        node("Education").assertExists()
        tap("Save expense")

        assertFormClosed()
        assertEquals(Category.EDUCATION, server.added.single().category)
    }

    /**
     * Matches a button of a choice by its text.
     *
     * Throws no exceptions.
     *
     * @param text the text.
     * @return the matcher.
     */
    private fun isSelectableWithText(text: String) = isSelectable() and hasText(text)

    /**
     * The choices side by side are high enough to tap (UX-1).
     *
     * @throws AssertionError if one is lower than 48 dp.
     */
    @Test
    fun ux1_theChoicesAreHighEnoughToTap() {
        openForm()

        listOf("Today", "Yesterday", "UPI", "Prepaid card").forEach { choice ->
            rule.onNode(isSelectableWithText(choice)).assertHeightIsAtLeast(48.dp)
        }
    }

    /**
     * Choosing a category takes the cursor out of its field, so that the keyboard does not come
     * back by itself and move "Save".
     *
     * @throws AssertionError if the field keeps the cursor.
     */
    @Test
    fun exp11_choosingACategoryLeavesNoFieldWithTheCursor() {
        openForm()
        typeExpense()
        node(MORE).performScrollTo().performClick()
        node("Description").assertIsFocused()

        node("Not chosen").performScrollTo().performClick()
        node("Dining").performScrollTo().performClick()

        node("Description").assertIsNotFocused()
    }

    /**
     * Opening the date picker takes the cursor out of its field, so that the keyboard does not
     * come back when the picker closes.
     *
     * @throws AssertionError if the field keeps the cursor.
     */
    @Test
    fun exp11_openingTheDatePickerLeavesNoFieldWithTheCursor() {
        openForm()
        typeExpense()
        node("Description").assertIsFocused()

        node("Other date").performScrollTo().performClick()
        tap("Cancel")

        node("Description").assertIsNotFocused()
    }

    /**
     * Another day is chosen in the date picker, where tomorrow cannot be chosen.
     *
     * @throws AssertionError if tomorrow can be chosen, or another day is sent.
     */
    @Test
    fun exp1_anotherDayIsChosenAndNoFutureOne() {
        val today = todayInIndia()
        val day = today.minusDays(3)
        val spoken = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)
        openForm()
        typeExpense()

        node("Other date").performScrollTo().performClick()
        val tomorrow = today.plusDays(1)
        if (tomorrow.month == today.month) {
            rule.onNodeWithText(tomorrow.format(spoken), substring = true).assertIsNotEnabled()
        }
        if (day.month != today.month) {
            rule.onNodeWithContentDescription("Change to previous month").performClick()
        }
        rule.onNodeWithText(day.format(spoken), substring = true).performClick()
        tap("OK")

        val shown = DateTimeFormatter.ofPattern(
            if (day.year == today.year) "d MMM" else "d MMM yyyy",
            Locale.ENGLISH,
        )
        node(day.format(shown)).assertIsSelected()
        tap("Save expense")
        assertFormClosed()
        assertEquals(day, server.added.single().date)
    }

    /**
     * The payment mode of the last saved expense is preselected in the next form.
     *
     * @throws AssertionError if it is not.
     */
    @Test
    fun exp2_theLastUsedPaymentModeIsPreselected() {
        openForm()
        typeExpense()
        node("Prepaid card").performScrollTo().performClick()
        tap("Save expense")
        assertFormClosed()

        tapAdd()

        node("Prepaid card").performScrollTo().assertIsSelected()
        node("UPI").assertIsNotSelected()
    }

    /**
     * The mode for net banking has the specification's name, and choosing it sends that mode.
     *
     * @throws AssertionError if it has another name, or another mode is sent.
     */
    @Test
    fun exp2_netBankingIsCalledByThatName() {
        openForm()
        typeExpense()

        node("Net banking").performScrollTo().performClick().assertIsSelected()
        tap("Save expense")

        assertFormClosed()
        assertEquals(PaymentMode.NETBANKING, server.added.single().paymentMode)
    }

    /**
     * The close button and the back button leave nothing behind: the next form is empty.
     *
     * @throws AssertionError if text comes back.
     */
    @Test
    fun exp10_aClosedFormStartsEmptyAgain() {
        openForm()
        typeExpense()
        rule.onNodeWithContentDescription("Close").performClick()
        assertFormClosed()

        tapAdd()
        rule.onAllNodesWithText("Made-up auto ride").fetchSemanticsNodes().also {
            assertEquals(0, it.size)
        }
        typeExpense()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        assertFormClosed()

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
        assertEquals(0, server.added.size)
    }

    /**
     * The typed text stays when the screen is made again, as when the phone is turned.
     *
     * @throws AssertionError if text is lost.
     */
    @Test
    fun app3_typedTextStaysWhenTheScreenIsTurned() {
        openForm()
        typeExpense()
        rule.waitForIdle()

        rule.activityRule.scenario.recreate()
        rule.activityRule.scenario.onActivity { it.setContent(content = screen) }

        node("Bill amount").assertTextContains("₹180")
        node("Description").assertTextContains("Made-up auto ride")
    }

    /**
     * While the expense is sent, neither the close button nor Back closes the form, so a save
     * that fails is seen, with the text still there.
     *
     * @throws AssertionError if the form closes.
     */
    @Test
    fun app3_theFormCannotBeClosedWhileItSaves() {
        val answer = CompletableDeferred<Unit>()
        expenses.onAdd = {
            answer.await()
            ApiResult.Failure(ApiFailure.NoConnection)
        }
        openForm()
        typeExpense()
        tap("Save expense")
        node("Saving").assertIsDisplayed()

        rule.onNodeWithContentDescription("Close").assertIsNotEnabled().performClick()
        node("Saving").assertIsDisplayed()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        node("Saving").assertIsDisplayed()
        answer.complete(Unit)

        node("Not saved. There is no connection.").assertIsDisplayed()
        node("Description").assertTextContains("Made-up auto ride")
        rule.onNodeWithContentDescription("Close").performClick()
        assertFormClosed()
    }

    /**
     * The form is left open past midnight: "Yesterday" is the day before the new day.
     *
     * @throws AssertionError if the day before the old one is sent.
     */
    @Test
    fun exp1_yesterdayAfterMidnightIsTheDayBeforeTheNewDay() {
        val clock = openFormWithClock()
        typeExpense()
        clock.now += Duration.ofDays(1)

        node("Yesterday").performScrollTo().performClick().assertIsSelected()
        tap("Save expense")

        rule.waitForIdle()
        assertEquals(LocalDate.of(2026, 12, 28), server.added.single().date)
    }

    /**
     * The app comes back after midnight: a day that was "Yesterday" shows as its date.
     *
     * @throws AssertionError if the form still shows the old day.
     */
    @Test
    fun exp1_aFormThatComesBackAfterMidnightShowsTheNewDay() {
        val clock = openFormWithClock()
        node("Yesterday").performScrollTo().performClick()
        clock.now += Duration.ofDays(1)

        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        node("27 Dec").performScrollTo().assertIsSelected()
    }

    /**
     * The date picker opens on the new day when the form was left open past midnight.
     *
     * @throws AssertionError if the new day cannot be chosen.
     */
    @Test
    fun exp1_thePickerOffersTheNewDayAfterMidnight() {
        val clock = openFormWithClock()
        typeExpense()
        clock.now += Duration.ofDays(1)

        node("Other date").performScrollTo().performClick()

        rule.onNodeWithText("December 29, 2026", substring = true).performClick()
        tap("OK")
        tap("Save expense")
        rule.waitForIdle()
        assertEquals(LocalDate.of(2026, 12, 29), server.added.single().date)
    }

    /**
     * A second "Save" with the same mistake scrolls to its message again.
     *
     * @throws AssertionError if the message is not seen.
     */
    @Test
    fun exp5_aSecondSaveScrollsToTheMessageAgain() {
        openShortForm()
        typeExpense("500")
        node(MORE).performScrollTo().performClick()
        type("Expected back", "600")
        val message = "Expected back cannot be more than the amount paid, ₹500."
        tap("Save expense")
        node(message).assertIsDisplayed()
        node("Notes").performScrollTo()
        node(message).assertIsNotDisplayed()

        tap("Save expense")

        node(message).assertIsDisplayed()
        assertEquals(0, server.added.size)
    }

    /**
     * Correcting the first mistake does not scroll to the next one while the user types.
     *
     * @throws AssertionError if the field that is typed in leaves the screen.
     */
    @Test
    fun exp5_correctingAFieldDoesNotScrollAway() {
        openShortForm()
        typeExpense("500")
        node(MORE).performScrollTo().performClick()
        type("Notes", "x".repeat(1001))
        type("Expected back", "600")
        tap("Save expense")
        node("Use at most 1,000 characters.").assertExists()

        node("Expected back").performTextReplacement("400")

        node("Expected back").assertIsDisplayed()
        node("Use at most 1,000 characters.").assertIsNotDisplayed()
    }

    /**
     * Opens the form 360 dp wide, as in the design.
     *
     * Throws no exceptions.
     *
     * @param fontScale text size setting of the phone.
     */
    private fun openNarrow(fontScale: Float) {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                Box(Modifier.width(360.dp)) { screen() }
            }
        }
        tapAdd()
    }

    /**
     * Opens the narrow form with a shared expense of the given amounts.
     *
     * Throws no exceptions.
     *
     * @param fontScale text size setting of the phone.
     * @param bill the bill amount, all of which was paid.
     * @param back what is expected back.
     */
    private fun showAmounts(fontScale: Float, bill: String, back: String) {
        openNarrow(fontScale)
        node("Bill amount").performTextInput(bill)
        node(MORE).performScrollTo().performClick()
        type("Expected back", back)
    }

    /**
     * Checks that an amount of the strip is on one line, and that its cell shows all of it.
     *
     * @param node the field or the text with the amount.
     * @throws AssertionError if it breaks or is cut off.
     */
    private fun assertWhole(node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performScrollTo()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertEquals(1, layout.lineCount)
        val needed = layout.multiParagraph.maxIntrinsicWidth
        val room = node.fetchSemanticsNode().size.width
        assertTrue("$needed pixels of text in $room", needed <= room)
    }

    /**
     * Checks the three amounts of the strip.
     *
     * @param mine the text of "My expense".
     * @throws AssertionError if one breaks or is cut off.
     */
    private fun assertAmountsWhole(mine: String) {
        assertWhole(node("Amount paid"))
        assertWhole(node("Expected back"))
        // The bill and the amount paid can hold the same text, so only a text that is not typed.
        assertWhole(rule.onNode(hasText(mine) and !hasSetTextAction(), useUnmergedTree = true))
    }

    /**
     * Says whether the amount paid and the own expense stand side by side.
     *
     * Throws no exceptions.
     *
     * @return whether their cells have the same top.
     */
    private fun sideBySide(): Boolean =
        node("Amount paid").fetchSemanticsNode().positionInRoot.y ==
            node("My expense").fetchSemanticsNode().positionInRoot.y

    /**
     * Usual amounts stand side by side, as in the design.
     *
     * @throws AssertionError if they are stacked or break.
     */
    @Test
    fun mon9_usualAmountsStandSideBySide() {
        showAmounts(1f, "3000", "2000")

        assertAmountsWhole("₹1,000")
        assertTrue(sideBySide())
    }

    /**
     * The largest amount never breaks inside its number, at the normal text size.
     *
     * @throws AssertionError if it breaks or is cut off.
     */
    @Test
    fun mon9_theLargestAmountStaysWholeAtTheNormalSize() {
        showAmounts(1f, "100000000", "0")

        assertAmountsWhole("₹10,00,00,000")
    }

    /**
     * The same with all three amounts in crores, and larger text.
     *
     * @throws AssertionError if one breaks or is cut off.
     */
    @Test
    fun mon9_ux2_amountsInCroresStayWholeWithLargerText() {
        showAmounts(1.3f, "100000000", "12345678.50")

        assertAmountsWhole("₹8,76,54,321.50")
    }

    /**
     * The same with the largest text.
     *
     * @throws AssertionError if one breaks or is cut off.
     */
    @Test
    fun mon9_ux2_theLargestAmountStaysWholeWithTheLargestText() {
        showAmounts(2f, "100000000", "0")

        assertAmountsWhole("₹10,00,00,000")
    }

    /**
     * With the largest text a long category name goes below its label, which stays one word.
     *
     * @throws AssertionError if the label breaks.
     */
    @Test
    fun ux2_aLongCategoryNameDoesNotBreakItsLabel() {
        openNarrow(2f)
        node(MORE).performScrollTo().performClick()
        node("Not chosen").performScrollTo().performClick()

        node("Bills & recharges").performScrollTo().performClick()

        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("Category", useUnmergedTree = true)
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
    }

    /**
     * A field keeps the cursor when its growing amount moves the cells below each other.
     *
     * @throws AssertionError if the cursor is lost.
     */
    @Test
    fun mon9_aFieldKeepsTheCursorWhileTheCellsMove() {
        showAmounts(1f, "100000000", "0")
        type("Amount paid", "5")
        type("Expected back", "0")
        node("Amount paid").performScrollTo().performClick().assertIsFocused()

        node("Amount paid").performTextReplacement("100000000")

        node("Amount paid").assertIsFocused().assertTextContains("₹10,00,00,000")
    }
}
