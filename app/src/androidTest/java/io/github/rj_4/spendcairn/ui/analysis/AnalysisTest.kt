package io.github.rj_4.spendcairn.ui.analysis

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.BreakdownTotals
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.ReportPeriod
import io.github.rj_4.spendcairn.data.madeUpBreakdown
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Tests the Analysis screen with its Breakdown tab. */
class AnalysisTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()

    /** Every period that was asked for. */
    private val asked = mutableListOf<ReportPeriod>()

    /** Lets the server answer. Throws no exceptions. */
    @Before
    fun answer() {
        expenses.onBreakdown = { period ->
            asked += period
            ApiResult.Success(madeUpBreakdown())
        }
    }

    /**
     * Shows the screen, on 23 December 2026.
     *
     * Throws no exceptions.
     */
    private fun open() = rule.setContent {
        TaxiTheme {
            AnalysisRoute(
                displayName = "Asha",
                expenses = expenses,
                onProfile = {},
                bottomBar = {},
                today = { LocalDate.of(2026, 12, 23) },
            )
        }
    }

    /**
     * A row of a category, which TalkBack reads as one.
     *
     * Throws no exceptions.
     *
     * @param name the category.
     * @param amount its amount, as shown.
     * @param percentage its percentage, as shown.
     * @return the matcher.
     */
    private fun row(name: String, amount: String, percentage: String): SemanticsMatcher =
        hasText(name) and hasText(amount) and hasText(percentage)

    /**
     * The tab shows the server's days, total, amounts and percentages, although the categories
     * do not add up to the total.
     *
     * @throws AssertionError if something else shows.
     */
    @Test
    fun ana1_mon10_theServersTotalsAndPercentagesAreShown() {
        open()

        rule.onNode(
            hasText("Analysis") and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),
        ).assertIsDisplayed()
        rule.onNodeWithText("Breakdown").assertIsSelected()
        rule.onNodeWithText("Current month").assertIsDisplayed()
        rule.onNode(hasText("1-23 Dec 2026") and hasText("₹52,423.50")).assertIsDisplayed()
        rule.onNode(row("Other household", "₹20,500", "39.1%")).assertIsDisplayed()
        rule.onNode(row("Groceries", "₹3,564.50", "6.8%")).assertIsDisplayed()
        rule.onNode(row("Other", "₹349", "0.7%")).performScrollTo().assertIsDisplayed()
    }

    /**
     * The view switch shows the other total and categories, and asks for nothing.
     *
     * @throws AssertionError if the view does not change or something is asked for.
     */
    @Test
    fun ana6_theViewCanBeSwitchedToTotalPaid() {
        open()

        rule.onNodeWithText("My expenses").performClick()
        rule.onNodeWithText("Total paid").performClick()

        rule.onNodeWithText("Total paid").assertIsDisplayed()
        rule.onNode(hasText("1-23 Dec 2026") and hasText("₹55,803.50")).assertIsDisplayed()
        rule.onNode(row("Dining", "₹6,795", "100.0%")).assertIsDisplayed()
        rule.onNodeWithText("Groceries").assertDoesNotExist()
        assertEquals(1, asked.size)
    }

    /**
     * Another period is asked for, and shows its name.
     *
     * @throws AssertionError if it is not.
     */
    @Test
    fun ana1_anotherPeriodCanBeChosen() {
        open()

        rule.onNodeWithText("Current month").performClick()
        rule.onNodeWithText("All time").performClick()

        rule.onNodeWithText("Current month").assertDoesNotExist()
        rule.onNode(hasText("All time") and hasText("₹52,423.50")).assertIsDisplayed()
        assertEquals(ReportPeriod(ListPeriod.ALL_TIME), asked.last())
    }

    /**
     * "Custom dates" opens the date picker, and its cross goes back without another request.
     *
     * @throws AssertionError if the picker does not open or close.
     */
    @Test
    fun ana1_customDatesOpenThePicker() {
        open()
        rule.onNodeWithText("Current month").performClick()

        rule.onNodeWithText("Custom dates").performScrollTo().performClick()
        rule.onNodeWithText("Choose a first and a last day").assertIsDisplayed()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.onNodeWithText("Current month").assertIsDisplayed()
        assertEquals(1, asked.size)
    }

    /**
     * A period without expenses says so, and shows no total.
     *
     * @throws AssertionError if a total shows.
     */
    @Test
    fun ana1_anEmptyPeriodSaysSo() {
        val none = BreakdownTotals(BigDecimal.ZERO, emptyList())
        expenses.onBreakdown = {
            ApiResult.Success(
                madeUpBreakdown().copy(hasExpenses = false, myExpenses = none, totalPaid = none),
            )
        }

        open()

        rule.onNodeWithText("No expenses in this period").assertIsDisplayed()
        rule.onNodeWithText("1-23 Dec 2026").assertDoesNotExist()
    }

    /**
     * A view with a total of 0 shows it, and says that no category has an amount.
     *
     * @throws AssertionError if the message is missing.
     */
    @Test
    fun ana6_aViewWithoutAmountsSaysSo() {
        expenses.onBreakdown = {
            ApiResult.Success(
                madeUpBreakdown().copy(myExpenses = BreakdownTotals(BigDecimal.ZERO, emptyList())),
            )
        }

        open()

        rule.onNode(hasText("1-23 Dec 2026") and hasText("₹0")).assertIsDisplayed()
        rule.onNodeWithText("No category has an amount in this view.").assertIsDisplayed()
    }

    /**
     * A load that failed says why, and Retry asks again.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun app3_aFailedLoadOffersRetry() {
        expenses.onBreakdown = { ApiResult.Failure(ApiFailure.NoConnection) }
        open()
        rule.onNodeWithText("Retry").assertIsDisplayed()

        answer()
        rule.onNodeWithText("Retry").performClick()

        rule.onNode(row("Groceries", "₹3,564.50", "6.8%")).assertIsDisplayed()
    }
}
