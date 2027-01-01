package io.github.rj_4.spendcairn.ui.analysis

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.BreakdownTotals
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.ReportPeriod
import io.github.rj_4.spendcairn.data.madeUpBreakdown
import io.github.rj_4.spendcairn.data.madeUpShare
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
     * Shows the screen.
     *
     * Throws no exceptions.
     *
     * @param fontScale the phone's font size.
     * @param width how wide the screen is, or unspecified for the phone's width.
     * @param today gives the current date.
     */
    private fun open(
        fontScale: Float = 1f,
        width: Dp = Dp.Unspecified,
        today: () -> LocalDate = { LocalDate.of(2026, 12, 23) },
    ) = rule.setContent {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
            TaxiTheme {
                Box(if (width == Dp.Unspecified) Modifier else Modifier.requiredWidth(width)) {
                    AnalysisRoute(
                        displayName = "Asha",
                        expenses = expenses,
                        drafts = SavedStateHandle(),
                        onProfile = {},
                        bottomBar = {},
                        today = today,
                    )
                }
            }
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
     * "Custom dates" opens the date picker, and both its cross and the back button go back
     * without another request.
     *
     * @throws AssertionError if the picker does not open or close.
     */
    @Test
    fun ana1_customDatesOpenThePickerWhichCanBeClosed() {
        open()
        val closes = listOf<() -> Unit>(
            { rule.onNodeWithContentDescription("Close").performClick() },
            { rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() } },
        )

        closes.forEach { close ->
            rule.onNodeWithText("Current month").performClick()
            rule.onNodeWithText("Custom dates").performScrollTo().performClick()
            rule.onNodeWithText("Choose a first and a last day").assertIsDisplayed()

            close()

            rule.onNodeWithText("Current month").assertIsDisplayed()
        }
        assertEquals(1, asked.size)
    }

    /**
     * Two chosen days are asked for, and the bar and the title write them the same way.
     *
     * @throws AssertionError if other days are asked for or written differently.
     */
    @Test
    fun ana1_twoChosenDatesAreAskedForAndWrittenTheSameWay() {
        // The picker opens on the month of the phone's date.
        val first = LocalDate.now().withDayOfMonth(1)
        val second = first.plusDays(1)
        val day = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
        expenses.onBreakdown = { period ->
            asked += period
            val answer = madeUpBreakdown()
            ApiResult.Success(
                answer.copy(from = period.from ?: answer.from, to = period.to ?: answer.to),
            )
        }
        open()
        rule.onNodeWithText("Current month").performClick()
        rule.onNodeWithText("Custom dates").performScrollTo().performClick()

        rule.onNodeWithText(day.format(first), substring = true).performClick()
        rule.onNodeWithText(day.format(second), substring = true).performClick()
        rule.onNodeWithText("Use these dates").performClick()

        val days = spanText(first, second)
        rule.onNode(hasText(days) and hasClickAction()).assertIsDisplayed()
        rule.onNode(hasText(days) and hasText("₹52,423.50")).assertIsDisplayed()
        assertEquals(ReportPeriod(ListPeriod.CUSTOM, first, second), asked.last())
    }

    /**
     * Coming back on another day loads again.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun ana1_comingBackOnAnotherDayLoadsAgain() {
        var date = LocalDate.of(2026, 12, 23)
        open(today = { date })
        rule.waitForIdle()

        date = date.plusDays(1)
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()

        assertEquals(2, asked.size)
    }

    /**
     * On a narrow phone, amounts of a crore stay whole (UX-1, MON-9).
     *
     * @throws AssertionError if an amount or a percentage breaks or is cut off.
     */
    @Test
    fun ux1_mon9_largeAmountsStayOnOneLine() = assertAmountsStayWhole(fontScale = 1f)

    /**
     * As [ux1_mon9_largeAmountsStayOnOneLine], with the largest text.
     *
     * @throws AssertionError if an amount or a percentage breaks or is cut off.
     */
    @Test
    fun ux1_mon9_largeAmountsStayOnOneLineWithTheLargestText() =
        assertAmountsStayWhole(fontScale = 2f)

    /**
     * Shows crore amounts under a long category name, 320 dp wide, and checks that each number
     * has one line.
     *
     * @param fontScale the phone's font size.
     * @throws AssertionError if an amount or a percentage breaks or is cut off.
     */
    private fun assertAmountsStayWhole(fontScale: Float) {
        val large = BreakdownTotals(
            BigDecimal("123456789.50"),
            listOf(madeUpShare(Category.BILLS_RECHARGES, "12345678.50", "100.0")),
        )
        expenses.onBreakdown = { ApiResult.Success(madeUpBreakdown().copy(myExpenses = large)) }

        open(fontScale = fontScale, width = 320.dp)

        listOf("₹12,34,56,789.50", "₹1,23,45,678.50", "100.0%").forEach { text ->
            val layouts = mutableListOf<TextLayoutResult>()
            val node = rule.onNodeWithText(text, useUnmergedTree = true)
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertEquals(text, 1, layout.lineCount)
            val needed = layout.multiParagraph.maxIntrinsicWidth
            val room = node.fetchSemanticsNode().size.width
            assertTrue("$text needs $needed pixels in $room", needed <= room + 1)
        }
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
