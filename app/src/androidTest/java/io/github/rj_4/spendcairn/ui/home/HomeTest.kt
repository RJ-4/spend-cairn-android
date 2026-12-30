package io.github.rj_4.spendcairn.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpenseTotals
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.SUMMARY_JSON
import io.github.rj_4.spendcairn.data.Summary
import io.github.rj_4.spendcairn.data.SummaryFilter
import io.github.rj_4.spendcairn.data.SummaryPeriod
import io.github.rj_4.spendcairn.data.apiJson
import io.github.rj_4.spendcairn.data.madeUpCategory
import io.github.rj_4.spendcairn.data.madeUpSummary
import io.github.rj_4.spendcairn.ui.list.datesText
import io.github.rj_4.spendcairn.ui.signedin.BottomBar
import io.github.rj_4.spendcairn.ui.signedin.Tab
import io.github.rj_4.spendcairn.ui.theme.DarkTaxiColors
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The date that the tests take for today, a Tuesday. */
private val TODAY = LocalDate.of(2026, 12, 29)

/** The answer of the server, read as the app reads it. */
private val ANSWER = apiJson.decodeFromString<Summary>(SUMMARY_JSON)

/** An empty period, as the server answers it. */
private val EMPTY = madeUpSummary().copy(
    hasExpenses = false,
    totals = ExpenseTotals(BigDecimal("0.00"), BigDecimal("0.00"), BigDecimal("0.00")),
    myExpenseCategories = emptyList(),
    totalPaidCategories = emptyList(),
)

/**
 * Tests the home screen with its panel of periods and date picker, as a user sees them, with a
 * server that answers what the test says.
 */
class HomeTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()

    /** Every period that was asked for. */
    private val asked = mutableListOf<SummaryFilter>()

    /** What the user tapped that leads elsewhere. */
    private val tapped = mutableListOf<String>()

    /** Every filter that Home gave for the expense list. */
    private val listed = mutableListOf<ExpenseFilter>()

    /**
     * Shows Home with the bottom bar. The system's bars take no room from it, so what is seen does
     * not depend on the phone.
     *
     * Throws no exceptions.
     *
     * @param fontScale text size setting of the phone. 2 is the largest.
     * @param dark whether to use dark mode.
     * @param today gives the current date in India.
     * @param answer what the server answers to each request.
     */
    private fun show(
        fontScale: Float = 1f,
        dark: Boolean = false,
        today: () -> LocalDate = { TODAY },
        answer: suspend (SummaryFilter) -> ApiResult<Summary> = { ApiResult.Success(ANSWER) },
    ) {
        expenses.onSummary = { filter ->
            asked += filter
            answer(filter)
        }
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                TaxiTheme(dark = dark) {
                    Box(Modifier.size(360.dp, 740.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                        HomeRoute(
                            displayName = "Asha",
                            expenses = expenses,
                            onAdd = { tapped += "add" },
                            onCategory = { listed += it },
                            onLogOut = { tapped += "logOut" },
                            bottomBar = { BottomBar(Tab.HOME, {}) { tapped += "plus" } },
                            today = today,
                        )
                    }
                }
            }
        }
    }

    /**
     * Finds the row of a stone, which TalkBack reads as one button with the name and the amount.
     *
     * Throws no exceptions.
     *
     * @param name the category's name.
     * @return the node.
     */
    private fun stone(name: String) = rule.onNode(hasText(name) and hasClickAction())

    /**
     * Finds one half of the switch between the views.
     *
     * Throws no exceptions.
     *
     * @param name its name.
     * @return the node.
     */
    private fun view(name: String) = rule.onNode(hasText(name) and isSelectable())

    /**
     * Taps the title of the period and then a choice of the panel.
     *
     * @param title the title that shows.
     * @param choice the choice.
     * @throws AssertionError if one of them is not there.
     */
    private fun choose(title: String, choice: String) {
        rule.onNodeWithText(title).performClick()
        rule.onNodeWithText(choice).performScrollTo().performClick()
    }

    /**
     * Checks that a text is laid out on one line.
     *
     * @param text the whole text.
     * @throws AssertionError if it is not there once, or takes more lines.
     */
    private fun assertOneLine(text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(text, 1, layouts.single().lineCount)
    }

    /**
     * The title, the totals and the stones are those of the server's answer, written with Indian
     * grouping and with paise hidden when zero (MON-9). The app opens on the current month.
     *
     * @throws AssertionError if something else shows.
     */
    @Test
    fun home1_home2_mon9_theShownFiguresAreThoseOfTheApiAnswer() {
        show()

        rule.onNodeWithText("December 2026").assertIsDisplayed()
        rule.onNode(hasText("₹52,423.50") and hasText("My expenses")).assertIsDisplayed()
        rule.onNodeWithText("Total paid ₹55,803.50").assertIsDisplayed()
        rule.onNodeWithText("Pending back ₹2,930").assertIsDisplayed()
        stone("Other household").assert(hasText("₹20,500"))
        stone("Groceries").assert(hasText("₹3,564.50"))
        view("My expenses").assertIsSelected()
        assertEquals(listOf(SummaryFilter()), asked)
    }

    /**
     * The switch changes the main number and the stones, without asking the server again.
     *
     * @throws AssertionError if one of them stays, or a request is made.
     */
    @Test
    fun home3_theSwitchChangesTheMainNumberAndTheStones() {
        show()

        view("Total paid").performClick()

        rule.onNode(hasText("₹55,803.50") and hasText("Total paid")).assertIsDisplayed()
        rule.onNodeWithText("My expenses ₹52,423.50").assertIsDisplayed()
        rule.onNodeWithText("Pending back ₹2,930").assertIsDisplayed()
        stone("Dining").assert(hasText("₹6,795"))
        stone("Groceries").assertDoesNotExist()
        view("Total paid").assertIsSelected()
        view("My expenses").assertIsNotSelected()

        view("My expenses").performClick()

        stone("Groceries").assertExists()
        stone("Dining").assertDoesNotExist()
        assertEquals(1, asked.size)
    }

    /**
     * The largest category lies at the bottom, and each one is a button of at least 48 dp, with
     * its name and amount in words (UX-2).
     *
     * @throws AssertionError if the order or a size is wrong.
     */
    @Test
    fun home4_ux2_theStonesStandLargestAtTheBottomAndCanBeTapped() {
        show()

        val names = listOf("Other", "Insurance", "Groceries", "Tax payments", "Other household")
        val tops = names.map { name ->
            stone(name)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                .assertHeightIsAtLeast(48.dp)
                .getUnclippedBoundsInRoot().top
        }

        assertEquals(tops.sortedBy { it.value }, tops)
    }

    /**
     * TalkBack reads the categories as the server sends them, largest first, although the largest
     * stone is drawn at the bottom (HOME-4, UX-2).
     *
     * @throws AssertionError if they are read in another order.
     */
    @Test
    fun home4_ux2_talkBackReadsTheCategoriesLargestFirst() {
        show()

        val rows = listOf("Other household", "Tax payments", "Groceries", "Insurance", "Other")
            .map { stone(it).fetchSemanticsNode() }
        val order = rows.map { it.config.getOrNull(SemanticsProperties.TraversalIndex) }

        assertEquals(listOf(0f, 1f, 2f, 3f, 4f), order)
        // The indices order only what is inside the same group.
        rows.forEach {
            assertEquals(true, it.parent?.config?.getOrNull(SemanticsProperties.IsTraversalGroup))
        }
    }

    /**
     * The title of the period is the screen's heading, and TalkBack reads it when an arrow has
     * opened another period (UX-2).
     *
     * @throws AssertionError if it is not a heading or not announced.
     */
    @Test
    fun home1_ux2_thePeriodTitleIsAHeadingThatIsAnnounced() {
        show { filter ->
            ApiResult.Success(
                if (filter.back == 0) ANSWER
                else ANSWER.copy(from = LocalDate.of(2026, 11, 1), to = LocalDate.of(2026, 11, 30)),
            )
        }
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        // The text itself must be the live region, not only the button around it.
        val announced =
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        rule.onNodeWithText("December 2026").assert(heading)
        rule.onNodeWithText("December 2026", useUnmergedTree = true).assert(announced)

        rule.onNodeWithContentDescription("Previous period").performClick()

        rule.onNodeWithText("November 2026").assert(heading)
        rule.onNodeWithText("November 2026", useUnmergedTree = true).assert(announced)
    }

    /**
     * A tap on a category gives the list the same period and that category.
     *
     * @throws AssertionError if the filter differs.
     */
    @Test
    fun home5_tappingACategoryAsksForItInTheList() {
        show()

        stone("Groceries").performScrollTo().performClick()

        assertEquals(
            listOf(ExpenseFilter(ListPeriod.CURRENT_MONTH, setOf(Category.GROCERIES))),
            listed,
        )
    }

    /**
     * An empty period shows a short message and a button that adds an expense, and no switch.
     *
     * @throws AssertionError if the message or the button is missing.
     */
    @Test
    fun home6_anEmptyPeriodSaysSoAndOffersToAddAnExpense() {
        show { ApiResult.Success(EMPTY) }

        rule.onNodeWithText("No expenses in this period")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assertIsDisplayed()
        rule.onNodeWithText("Add one and it becomes the first stone.").assertIsDisplayed()
        rule.onNode(hasText("₹0") and hasText("My expenses")).assertIsDisplayed()
        view("Total paid").assertDoesNotExist()
        rule.onNodeWithText("Add expense").assertIsDisplayed().performClick()

        assertEquals(listOf("add"), tapped)
    }

    /**
     * A period with expenses whose chosen view has no category shows zero and no stones, without
     * saying that the period is empty.
     *
     * @throws AssertionError if the message shows or the switch is gone.
     */
    @Test
    fun home4_home6_aViewWithoutCategoriesShowsZeroAndNoMessage() {
        val nothingMine = madeUpSummary().copy(
            totals = ExpenseTotals(BigDecimal("0.00"), BigDecimal("349.00"), BigDecimal("0.00")),
            myExpenseCategories = emptyList(),
            totalPaidCategories = listOf(madeUpCategory(Category.OTHER, "349.00")),
        )
        show { ApiResult.Success(nothingMine) }

        rule.onNode(hasText("₹0") and hasText("My expenses")).assertIsDisplayed()
        stone("Other").assertDoesNotExist()
        rule.onNodeWithText("No expenses in this period").assertDoesNotExist()
        view("Total paid").performClick()

        stone("Other").assert(hasText("₹349"))
    }

    /**
     * The title opens a panel with the current and previous week, month and year, "All time" and a
     * custom range. The current month is the chosen one.
     *
     * @throws AssertionError if a choice is missing or another one is chosen.
     */
    @Test
    fun home1_thePanelOffersEveryPeriodAndMarksTheShownOne() {
        show()

        rule.onNodeWithText("December 2026").performClick()

        rule.onNodeWithText("Current month").assertIsSelected()
        listOf(
            "Current week",
            "Previous week",
            "Previous month",
            "Current year",
            "Previous year",
            "All time",
            "Custom date range",
        ).forEach { rule.onNodeWithText(it).assertIsNotSelected().assertHasClickAction() }
        assertEquals(1, asked.size)
    }

    /**
     * A week is titled with its dates and a year with its number, both from the answer.
     *
     * @throws AssertionError if another period is asked for or the title differs.
     */
    @Test
    fun home1_aChosenPeriodIsAskedForAndTitledFromTheAnswer() {
        val monday = LocalDate.of(2026, 12, 21)
        show { filter ->
            ApiResult.Success(
                when (filter.period) {
                    SummaryPeriod.WEEK -> ANSWER.copy(from = monday, to = monday.plusDays(6))
                    else -> ANSWER
                },
            )
        }

        choose("December 2026", "Previous week")
        rule.onNodeWithText(datesText(monday, monday.plusDays(6))).assertIsDisplayed()

        choose(datesText(monday, monday.plusDays(6)), "Previous year")
        rule.onNodeWithText("2026").assertIsDisplayed()

        assertEquals(
            listOf(
                SummaryFilter(),
                SummaryFilter(SummaryPeriod.WEEK, back = 1),
                SummaryFilter(SummaryPeriod.CURRENT_YEAR, back = 1),
            ),
            asked,
        )
    }

    /**
     * The arrows step by a month, also further back than "previous", and the arrow forward is
     * disabled on the current one. Without an answer the title names the choice.
     *
     * @throws AssertionError if another period is asked for.
     */
    @Test
    fun home1_theArrowsStepBackAndForwardUpToTheCurrentPeriod() {
        show { filter ->
            if (filter.back == 0) ApiResult.Success(ANSWER)
            else ApiResult.Failure(ApiFailure.NoConnection)
        }
        val next = rule.onNodeWithContentDescription("Next period")
        val previous = rule.onNodeWithContentDescription("Previous period")
        next.assertIsNotEnabled()

        previous.performClick()
        rule.onNodeWithText("Previous month").assertIsDisplayed()
        next.assertIsEnabled()
        previous.performClick()
        rule.onNodeWithText("2 months ago").assertIsDisplayed()
        next.performClick()
        next.performClick()

        rule.onNodeWithText("December 2026").assertIsDisplayed()
        next.assertIsNotEnabled()
        assertEquals(listOf(0, 1, 2, 1, 0), asked.map { it.back })
    }

    /**
     * "All time" is titled with its name, not with the answer's days, and has no arrows.
     *
     * @throws AssertionError if another period is asked for, the title differs or an arrow shows.
     */
    @Test
    fun home1_allTimeIsTitledByItsNameAndHasNoArrows() {
        val all = ANSWER.copy(from = LocalDate.of(1900, 1, 1))
        show { filter ->
            ApiResult.Success(if (filter.period == SummaryPeriod.ALL_TIME) all else ANSWER)
        }

        choose("December 2026", "All time")

        rule.onNodeWithText("All time").assertIsDisplayed()
        rule.onAllNodesWithContentDescription("Previous period").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Next period").assertCountEquals(0)
        assertEquals(SummaryFilter(SummaryPeriod.ALL_TIME), asked.last())
    }

    /**
     * A custom range is chosen with the date range picker, titled with its dates, and has no
     * arrows.
     *
     * @throws AssertionError if other days are asked for or an arrow shows.
     */
    @Test
    fun home1_aCustomRangeIsChosenWithTheDatePickerAndHasNoArrows() {
        // The picker opens on the month of the phone's date.
        val first = LocalDate.now().withDayOfMonth(1)
        val second = first.plusDays(1)
        val day = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
        show { filter ->
            ApiResult.Success(
                if (filter.period == SummaryPeriod.CUSTOM) {
                    ANSWER.copy(from = filter.from!!, to = filter.to!!)
                } else {
                    ANSWER
                },
            )
        }

        choose("December 2026", "Custom date range")
        rule.onNodeWithText(day.format(first), substring = true).performClick()
        rule.onNodeWithText(day.format(second), substring = true).performClick()
        rule.onNodeWithText("Use these dates").performClick()

        rule.onNodeWithText(datesText(first, second)).assertIsDisplayed()
        rule.onAllNodesWithContentDescription("Previous period").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Next period").assertCountEquals(0)
        assertEquals(
            SummaryFilter(SummaryPeriod.CUSTOM, from = first, to = second),
            asked.last(),
        )
    }

    /**
     * Back closes the date picker and keeps the period.
     *
     * @throws AssertionError if Home does not come back or asks again.
     */
    @Test
    fun home1_backClosesTheDatePickerAndKeepsThePeriod() {
        show()
        choose("December 2026", "Custom date range")
        rule.onNodeWithText("Choose a first and a last day").assertIsDisplayed()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.onNodeWithText("December 2026").assertIsDisplayed()
        assertEquals(1, asked.size)
    }

    /**
     * While the answer is on its way, a spinner shows and no totals.
     *
     * @throws AssertionError if there is no spinner.
     */
    @Test
    fun home2_aSpinnerShowsWhileHomeLoads() {
        show { awaitCancellation() }

        rule.onNodeWithContentDescription("Loading").assertIsDisplayed()
        rule.onNodeWithText("Current month").assertIsDisplayed()
        rule.onAllNodesWithText("My expenses").assertCountEquals(0)
    }

    /**
     * A failure says why, and Retry loads Home.
     *
     * @throws AssertionError if the message or the retry is missing.
     */
    @Test
    fun app3_aFailureCanBeRetried() {
        var online = false
        show {
            if (online) ApiResult.Success(ANSWER)
            else ApiResult.Failure(ApiFailure.NoConnection)
        }
        rule.onNodeWithText("No connection").assertIsDisplayed()

        online = true
        rule.onNodeWithText("Retry").performClick()

        rule.onNodeWithText("December 2026").assertIsDisplayed()
        stone("Other household").assertExists()
    }

    /**
     * Coming back on another day loads again.
     *
     * @throws AssertionError if it does not.
     */
    @Test
    fun home1_comingBackOnAnotherDayLoadsAgain() {
        var date = TODAY
        show(today = { date })
        rule.waitForIdle()

        date = TODAY.plusDays(1)
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()

        assertEquals(2, asked.size)
    }

    /**
     * With the largest text the large totals stay whole, and everything can still be reached
     * (UX-1).
     *
     * @throws AssertionError if an amount breaks or something cannot be scrolled to.
     */
    @Test
    fun ux1_mon9_withTheLargestTextAmountsStayWholeAndAllIsWithinReach() {
        val large = madeUpSummary().copy(
            totals = ExpenseTotals(
                BigDecimal("12345678.50"),
                BigDecimal("13456789.50"),
                BigDecimal("2930.00"),
            ),
            myExpenseCategories = listOf(
                madeUpCategory(Category.ENTERTAINMENT, "12345678.00"),
                madeUpCategory(Category.BILLS_RECHARGES, "349.00"),
            ),
        )
        show(fontScale = 2f) { ApiResult.Success(large) }

        assertOneLine("₹1,23,45,678.50")
        assertOneLine("Total paid ₹1,34,56,789.50")
        stone("Entertainment").performScrollTo().assertIsDisplayed()
        assertOneLine("₹1,23,45,678")
        assertOneLine("Entertainment")
        stone("Bills & recharges").performScrollTo().assertIsDisplayed()
        view("Total paid").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("December 2026").assertIsDisplayed()
        rule.onNodeWithContentDescription("Next period").assertIsDisplayed()
        rule.onNodeWithContentDescription("Account menu").assertIsDisplayed()
        rule.onNodeWithContentDescription("Add expense").assertIsDisplayed()
    }

    /**
     * A large amount beside a stone stays whole at the normal text size too: the stones give it
     * the room (MON-9).
     *
     * @throws AssertionError if it breaks.
     */
    @Test
    fun mon9_anAmountInCroresBesideAStoneStaysWhole() {
        val large = madeUpSummary().copy(
            myExpenseCategories = listOf(madeUpCategory(Category.OTHER_HOUSEHOLD, "9876543210.50")),
        )
        show { ApiResult.Success(large) }

        assertOneLine("₹9,87,65,43,210.50")
    }

    /**
     * In dark mode the screen has the dark page colour (UX-1).
     *
     * @throws AssertionError if it is drawn light.
     */
    @Test
    fun ux1_darkModeIsDrawnWithTheDarkColours() {
        show(dark = true)

        val picture = rule.onRoot().captureToImage().asAndroidBitmap()
        // A point at the left edge, between the arrow and the edge of the screen.
        assertEquals(DarkTaxiColors.bg.toArgb(), picture.getPixel(2, picture.height / 20))
        rule.onNodeWithText("December 2026").assertIsDisplayed()
        stone("Other household").assertExists()
        assertTrue(tapped.isEmpty())
    }
}
