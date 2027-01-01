package io.github.rj_4.spendcairn.ui.analysis

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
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
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.madeUpBreakdown
import io.github.rj_4.spendcairn.data.madeUpDay
import io.github.rj_4.spendcairn.data.madeUpMonth
import io.github.rj_4.spendcairn.data.madeUpTotals
import io.github.rj_4.spendcairn.data.madeUpTrend
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Tests the Trend tab of the Analysis screen. */
class TrendTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()

    /** The date in India. A test changes it before it opens the screen. */
    private var today = LocalDate.of(2026, 12, 23)

    /** Every month that was asked for, `null` for the current one. */
    private val asked = mutableListOf<YearMonth?>()

    /** Lets the server answer for the month that is asked for. Throws no exceptions. */
    @Before
    fun answer() {
        expenses.onBreakdown = { ApiResult.Success(madeUpBreakdown()) }
        expenses.onTrend = { month ->
            asked += month
            val trend = madeUpTrend()
            ApiResult.Success(trend.copy(month = month ?: YearMonth.from(today)))
        }
    }

    /**
     * Shows the Analysis screen and opens its Trend tab.
     *
     * Throws no exceptions.
     *
     * @param fontScale the phone's font size.
     * @param width how wide the screen is, or unspecified for the phone's width.
     * @param height how high the screen is, or unspecified for the phone's height.
     * @param date the date in India.
     */
    private fun open(
        fontScale: Float = 1f,
        width: Dp = Dp.Unspecified,
        height: Dp = Dp.Unspecified,
        date: LocalDate = today,
    ) {
        today = date
        val drafts = SavedStateHandle()
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                TaxiTheme {
                    var size: Modifier = Modifier
                    if (width != Dp.Unspecified) size = size.requiredWidth(width)
                    if (height != Dp.Unspecified) size = size.requiredHeight(height)
                    Box(size) {
                        AnalysisRoute(
                            displayName = "Asha",
                            expenses = expenses,
                            drafts = drafts,
                            onProfile = {},
                            bottomBar = {},
                            today = { today },
                        )
                    }
                }
            }
        }
        rule.onNodeWithText("Trend").performClick()
    }

    /**
     * The tab shows the server's totals, each day and each month, which TalkBack reads with their
     * amounts, and says that the current month is not over.
     *
     * @throws AssertionError if something is missing or differs.
     */
    @Test
    fun ana2_mon10_theDaysAndMonthsAreShownWithTheServersTotals() {
        open()

        rule.onNodeWithText("Trend").assertIsSelected()
        rule.onNodeWithText("December 2026").assertIsDisplayed()
        rule.onNode(hasText("December, day by day") and hasText("₹52,423.50")).assertIsDisplayed()
        rule.onNodeWithContentDescription("Tuesday, 1 December, ₹18,000").assertIsDisplayed()
        rule.onNodeWithContentDescription("Wednesday, 2 December, ₹0").assertIsDisplayed()
        rule.onNodeWithContentDescription("Thursday, 24 December, still to come")
            .assertIsDisplayed()
        rule.onNode(hasText("2026, month by month") and hasText("₹5,71,093.50"))
            .performScrollTo()
            .assertIsDisplayed()
        rule.onNodeWithContentDescription("January 2026, ₹41,200").performScrollTo()
            .assertIsDisplayed()
        rule.onNodeWithContentDescription("December 2026, ₹52,423.50, up to today")
            .performScrollTo()
            .assertIsDisplayed()
        rule.onNodeWithText("December runs to today, 23 Dec.").performScrollTo()
            .assertIsDisplayed()
    }

    /**
     * The view is shared with the other tab, and switching it asks for nothing.
     *
     * @throws AssertionError if the view does not change, is forgotten or something is asked for.
     */
    @Test
    fun ana6_theViewIsSharedByTheTabs() {
        open()

        rule.onNodeWithText("My expenses").performClick()
        rule.onNodeWithText("Total paid").performClick()

        rule.onNodeWithContentDescription("Tuesday, 1 December, ₹18,100").assertIsDisplayed()
        rule.onNode(hasText("December, day by day") and hasText("₹55,803.50")).assertIsDisplayed()
        rule.onNodeWithText("Breakdown").performClick()
        rule.onNode(hasText("1-23 Dec 2026") and hasText("₹55,803.50")).assertIsDisplayed()
        assertEquals(1, asked.size)
    }

    /**
     * A month of an earlier year can be chosen. Months to come cannot.
     *
     * @throws AssertionError if another month is asked for or a month to come can be chosen.
     */
    @Test
    fun ana2_anyMonthUpToTheCurrentOneCanBeChosen() {
        open()

        rule.onNodeWithText("December 2026").performClick()
        rule.onNodeWithContentDescription("December 2026").assertIsSelected()
        rule.onNodeWithContentDescription("Previous year").performClick()
        rule.onNodeWithContentDescription("March 2025").performClick()
        rule.waitForIdle()
        assertEquals(YearMonth.of(2025, 3), asked.last())

        rule.onNodeWithText("March 2025").performClick()
        rule.onNodeWithContentDescription("Next year").performClick()
        rule.onNodeWithContentDescription("Next year").assertIsNotEnabled()
        rule.onNodeWithContentDescription("December 2026").performClick()
        rule.waitForIdle()
        assertEquals(null, asked.last())
    }

    /**
     * Months after the current one cannot be chosen.
     *
     * @throws AssertionError if July can be chosen in June, or June cannot.
     */
    @Test
    fun ana2_monthsToComeCannotBeChosen() {
        open(date = LocalDate.of(2026, 6, 15))

        rule.onNodeWithText("June 2026").performClick()

        rule.onNodeWithContentDescription("June 2026").assertIsEnabled()
        rule.onNodeWithContentDescription("July 2026").assertIsNotEnabled()
    }

    /**
     * After the view is changed on one tab, the other starts at the top again.
     *
     * @throws AssertionError if the Trend tab is still scrolled down.
     */
    @Test
    fun ana6_aNewViewStartsEveryTabAtTheTop() {
        open(height = 480.dp)
        rule.onNodeWithText("December runs to today, 23 Dec.").performScrollTo()
        rule.onNodeWithText("December, day by day").assertIsNotDisplayed()
        rule.onNodeWithText("Breakdown").performClick()

        rule.onNodeWithText("My expenses").performClick()
        rule.onNodeWithText("Total paid").performClick()
        rule.onNodeWithText("Trend").performClick()

        rule.onNode(hasText("December, day by day")).assertIsDisplayed()
    }

    /**
     * With large text the days are a list, which has each day's exact amount (UX-1).
     *
     * @throws AssertionError if a day is missing.
     */
    @Test
    fun ux1_ana2_withTheLargestTextTheDaysAreListed() {
        open(fontScale = 2f)

        rule.onNodeWithContentDescription("Tuesday, 1 December, ₹18,000").performScrollTo()
            .assertIsDisplayed()
        rule.onNodeWithContentDescription("Thursday, 24 December, still to come")
            .assertDoesNotExist()
        rule.onNodeWithText("Tue 1 Dec", useUnmergedTree = true).assertExists()
    }

    /**
     * On a narrow phone, the totals of crores stay whole (UX-1, MON-9).
     *
     * @throws AssertionError if an amount breaks or is cut off.
     */
    @Test
    fun ux1_mon9_largeAmountsStayOnOneLine() = assertAmountsStayWhole(fontScale = 1f)

    /**
     * As [ux1_mon9_largeAmountsStayOnOneLine], with the largest text.
     *
     * @throws AssertionError if an amount breaks or is cut off.
     */
    @Test
    fun ux1_mon9_largeAmountsStayOnOneLineWithTheLargestText() =
        assertAmountsStayWhole(fontScale = 2f)

    /**
     * Shows crore amounts 320 dp wide, and checks that each total, the day list's amount, the
     * month's amount and the longest tab name have one line.
     *
     * @param fontScale the phone's font size.
     * @throws AssertionError if an amount breaks or is cut off.
     */
    private fun assertAmountsStayWhole(fontScale: Float) {
        // Its short form, 999.5Cr, is too wide for the calendar at every font size, so the days are a list.
        val large = "9995000000.50"
        val trend = madeUpTrend().copy(
            days = listOf(madeUpDay(LocalDate.of(2026, 12, 1), large, large)),
            dayTotals = madeUpTotals("223456789.50", large),
            months = listOf(madeUpMonth(YearMonth.of(2026, 12), large, large)),
            yearTotals = madeUpTotals("323456789.50", large),
        )
        expenses.onTrend = { ApiResult.Success(trend) }

        open(fontScale = fontScale, width = 320.dp)

        // How many texts show each: the amount of the one day is in the list and in its month.
        mapOf(
            "₹22,34,56,789.50" to 1,
            "₹32,34,56,789.50" to 1,
            "₹9,99,50,00,000.50" to 2,
            "Breakdown" to 1,
        ).forEach { (text, count) ->
            val nodes = rule.onAllNodesWithText(text, useUnmergedTree = true)
            nodes.assertCountEquals(count)
            repeat(count) { index ->
                val layouts = mutableListOf<TextLayoutResult>()
                val node = nodes[index]
                node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                val layout = layouts.single()
                assertEquals(text, 1, layout.lineCount)
                val needed = layout.multiParagraph.maxIntrinsicWidth
                val room = node.fetchSemanticsNode().size.width
                assertTrue("$text needs $needed pixels in $room", needed <= room + 1)
            }
        }
    }

    /**
     * A load that failed says why, and Retry asks again.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun app3_aFailedLoadOffersRetry() {
        expenses.onTrend = { ApiResult.Failure(ApiFailure.NoConnection) }
        open()
        rule.onNodeWithText("Retry").assertIsDisplayed()

        answer()
        rule.onNodeWithText("Retry").performClick()

        rule.onNodeWithContentDescription("Tuesday, 1 December, ₹18,000").assertIsDisplayed()
    }
}
