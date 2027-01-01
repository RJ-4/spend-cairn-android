package io.github.rj_4.spendcairn.ui.analysis

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.madeUpChange
import io.github.rj_4.spendcairn.data.madeUpComparison
import io.github.rj_4.spendcairn.data.madeUpComparisonTotals
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** What TalkBack reads for the groceries of the made-up comparison. */
private const val GROCERIES = "Groceries. Nov ₹3,890, Dec ₹3,564.50, down ₹325.50, 8.4%"

/** Tests the Compare tab of the Analysis screen. */
class CompareTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()

    /** Every month and other month that was asked for. */
    private val asked = mutableListOf<Pair<YearMonth?, YearMonth?>>()

    /** Lets the server answer for what is asked for. Throws no exceptions. */
    @Before
    fun answer() {
        expenses.onComparison = { month, with ->
            asked += month to with
            val comparison = madeUpComparison()
            val shown = month ?: comparison.month
            ApiResult.Success(
                comparison.copy(month = shown, with = with ?: shown.minusMonths(1)),
            )
        }
    }

    /**
     * Shows the Analysis screen and opens its Compare tab.
     *
     * Throws no exceptions.
     *
     * @param fontScale the phone's font size.
     * @param width how wide the screen is, or unspecified for the phone's width.
     */
    private fun open(fontScale: Float = 1f, width: Dp = Dp.Unspecified) {
        val drafts = SavedStateHandle()
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                TaxiTheme {
                    Box(if (width == Dp.Unspecified) Modifier else Modifier.requiredWidth(width)) {
                        AnalysisRoute(
                            displayName = "Asha",
                            expenses = expenses,
                            drafts = drafts,
                            onProfile = {},
                            bottomBar = {},
                            today = { LocalDate.of(2026, 12, 23) },
                        )
                    }
                }
            }
        }
        rule.onNodeWithText("Compare").performClick()
    }

    /**
     * The tab shows the server's change of the total and each category, which TalkBack reads with
     * both amounts and the change in words.
     *
     * @throws AssertionError if something is missing or differs.
     */
    @Test
    fun ana3_ux2_theChangeAndTheCategoriesAreShown() {
        open()

        rule.onNodeWithText("Compare").assertIsSelected()
        rule.onNodeWithText("December 2026").assertIsDisplayed()
        rule.onNodeWithText("With November").assertIsDisplayed()
        rule.onNodeWithContentDescription(
            "1-23 Dec compared with 1-23 Nov. up ₹14,233.50, 37.3%, from ₹38,190 to ₹52,423.50",
        ).assertIsDisplayed()
        rule.onNodeWithContentDescription(GROCERIES).performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Tax payments. Nov ₹0, Dec ₹12,500, up ₹12,500")
            .performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription(
            "Other household. Nov ₹20,500, Dec ₹20,500, no change",
        ).assertExists()
        rule.onNodeWithContentDescription(
            "Total. Nov ₹38,190, Dec ₹52,423.50, up ₹14,233.50, 37.3%",
        ).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("-325.50", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("-8.4%", useUnmergedTree = true).assertExists()
    }

    /**
     * The view is shared, and switching it asks for nothing.
     *
     * @throws AssertionError if the view does not change or something is asked for.
     */
    @Test
    fun ana6_theViewCanBeSwitched() {
        open()

        rule.onNodeWithText("My expenses").performClick()
        rule.onNodeWithText("Total paid").performClick()

        rule.onNodeWithContentDescription("Dining. Nov ₹2,800, Dec ₹3,515, up ₹715, 25.5%")
            .assertIsDisplayed()
        assertEquals(1, asked.size)
    }

    /**
     * The month and an earlier year can be chosen.
     *
     * @throws AssertionError if something else is asked for.
     */
    @Test
    fun ana3_theMonthAndTheOtherMonthCanBeChosen() {
        open()

        rule.onNodeWithText("With November").performClick()
        rule.onNodeWithText("With December 2025").performClick()
        rule.waitForIdle()
        assertEquals(YearMonth.of(2026, 12) to YearMonth.of(2025, 12), asked.last())
        rule.onNodeWithContentDescription(
            "Groceries. Dec 2025 ₹3,890, Dec 2026 ₹3,564.50, down ₹325.50, 8.4%",
        ).assertExists()

        rule.onNodeWithText("December 2026").performClick()
        rule.onNodeWithContentDescription("October 2026").performClick()
        rule.waitForIdle()
        assertEquals(YearMonth.of(2026, 10) to null, asked.last())
        rule.onNodeWithText("With September").assertIsDisplayed()
    }

    /**
     * With nothing earlier, the month's total is shown with "No earlier data" and no table.
     *
     * @throws AssertionError if the table or a change is shown.
     */
    @Test
    fun ana5_noEarlierDataShowsTheTotalOnly() {
        expenses.onComparison = { _, _ ->
            ApiResult.Success(madeUpComparison().copy(hasEarlierData = false))
        }

        open()

        rule.onNodeWithContentDescription("1-23 Dec 2026, ₹52,423.50").assertIsDisplayed()
        rule.onNodeWithText("No earlier data").assertIsDisplayed()
        rule.onNodeWithContentDescription(GROCERIES).assertDoesNotExist()
        assertEquals(0, rule.onAllNodesWithText("Category").fetchSemanticsNodes().size)
    }

    /**
     * With the largest text on a narrow phone, each category has its titles and amounts under its
     * name, and the three tabs' names and the amounts stay whole (UX-1).
     *
     * @throws AssertionError if a text breaks or is missing.
     */
    @Test
    fun ux1_ana3_largeTextStaysWholeOnANarrowPhone() =
        assertStaysWhole(fontScale = 2f, "Breakdown", "Trend", "Compare")

    /**
     * As [ux1_ana3_largeTextStaysWholeOnANarrowPhone], on a phone of the design's width, where
     * three tabs of equal width would break two names.
     *
     * @throws AssertionError if a text breaks or is missing.
     */
    @Test
    fun ux1_ana3_largeTextStaysWholeAtTheDesignsWidth() =
        assertStaysWhole(fontScale = 2f, "Breakdown", "Trend", "Compare", width = 360.dp)

    /**
     * As [ux1_ana3_largeTextStaysWholeOnANarrowPhone], with the normal text size.
     *
     * @throws AssertionError if a text breaks or is missing.
     */
    @Test
    fun ux1_mon9_largeAmountsStayWholeOnANarrowPhone() =
        assertStaysWhole(fontScale = 1f, "Breakdown", "Trend", "Compare")

    /**
     * Shows crores on a narrow screen, and checks that each amount and tab name has one line.
     *
     * @param fontScale the phone's font size.
     * @param tabs the names of the tabs.
     * @param width how wide the screen is.
     * @throws AssertionError if a text breaks or is cut off.
     */
    private fun assertStaysWhole(fontScale: Float, vararg tabs: String, width: Dp = 320.dp) {
        val totals = madeUpComparisonTotals(
            "223456789.50",
            "100000000.00",
            "123456789.50",
            "123.5",
            listOf(
                madeUpChange(Category.ENTERTAINMENT, "323456789.50", "1.00", "323456788.50", null),
            ),
        )
        expenses.onComparison = { _, _ ->
            ApiResult.Success(madeUpComparison().copy(myExpenses = totals))
        }

        open(fontScale = fontScale, width = width)

        listOf("32,34,56,789.50", "+32,34,56,788.50", "22,34,56,789.50", *tabs).forEach { text ->
            val node = rule.onNodeWithText(text, useUnmergedTree = true)
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertEquals(text, 1, layout.lineCount)
            val needed = layout.multiParagraph.maxIntrinsicWidth
            val room = node.fetchSemanticsNode().size.width
            assertTrue("$text needs $needed pixels in $room", needed <= room + 1)
        }
    }

    /**
     * A load that failed says why, and Retry asks again.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun app3_aFailedLoadOffersRetry() {
        expenses.onComparison = { _, _ -> ApiResult.Failure(ApiFailure.NoConnection) }
        open()
        rule.onNodeWithText("Retry").assertIsDisplayed()

        answer()
        rule.onNodeWithText("Retry").performClick()

        rule.onNodeWithContentDescription(GROCERIES).assertExists()
    }
}
