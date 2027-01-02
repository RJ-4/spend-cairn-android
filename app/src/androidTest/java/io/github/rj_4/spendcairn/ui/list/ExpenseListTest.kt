package io.github.rj_4.spendcairn.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpensePage
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.data.ExpenseTotals
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.apiJson
import io.github.rj_4.spendcairn.data.madeUpDayTotal
import io.github.rj_4.spendcairn.data.madeUpExpense
import io.github.rj_4.spendcairn.data.madeUpPage
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.listTitle
import io.github.rj_4.spendcairn.ui.signedin.BottomBar
import io.github.rj_4.spendcairn.ui.signedin.Tab
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The date that the tests take for today, a Wednesday. */
private val TODAY = LocalDate.of(2026, 12, 23)

/**
 * A made-up answer of `GET /expenses`, as the server writes it. Its totals are of more expenses
 * than the three on the page, so the app cannot have added them up.
 */
private val API_ANSWER = """
    {
      "from": "2026-12-01",
      "to": "2026-12-23",
      "totals": {
        "myExpenseAmount": "123456.50",
        "totalPaidAmount": "134567.00",
        "pendingBackAmount": "2930.00"
      },
      "expenses": [
        {
          "id": "a", "date": "2026-12-23", "description": "Made-up phone cover", "notes": null,
          "paymentMode": "UPI", "billAmount": "349.00", "paidAmount": "349.00",
          "expectedBackAmount": "0.00", "repaymentStatus": null, "myExpenseAmount": "349.00",
          "pendingBackAmount": "0.00", "category": "OTHER", "version": 0
        },
        {
          "id": "b", "date": "2026-12-22", "description": "Made-up dinner", "notes": null,
          "paymentMode": "CREDIT_CARD", "billAmount": "3000.00", "paidAmount": "3000.00",
          "expectedBackAmount": "2000.00", "repaymentStatus": "PENDING",
          "myExpenseAmount": "1000.00", "pendingBackAmount": "2000.00", "category": "DINING",
          "version": 0
        },
        {
          "id": "c", "date": "2025-12-05", "description": "Made-up pizza", "notes": null,
          "paymentMode": "CASH", "billAmount": "900.00", "paidAmount": "900.00",
          "expectedBackAmount": "450.00", "repaymentStatus": "RECEIVED",
          "myExpenseAmount": "450.00", "pendingBackAmount": "0.00", "category": "DINING",
          "version": 1
        }
      ],
      "nextCursor": null
    }
""".trimIndent()

/** [API_ANSWER] with the day totals, which are not the sums of the rows on the page. */
private val API_ANSWER_WITH_DAYS = API_ANSWER.replace(
    "\"nextCursor\": null",
    """
      "days": [
        { "date": "2026-12-23", "myExpenseAmount": "635.50" },
        { "date": "2026-12-22", "myExpenseAmount": "2640.00" },
        { "date": "2025-12-05", "myExpenseAmount": "450.00" }
      ],
      "nextCursor": null
    """.trimIndent(),
)

/**
 * Tests the expense list with its filter screen and date picker, as a user sees them, with a
 * server that answers what the test says.
 */
class ExpenseListTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()

    /** Every request for a page: the filter, and the page before for a further one. */
    private val asked = mutableListOf<Pair<ExpenseFilter, ExpensePage?>>()
    private val tapped = mutableListOf<String>()

    /**
     * Shows the list.
     *
     * Throws no exceptions.
     *
     * @param fontScale text size setting of the phone. 2 is the largest.
     * @param today gives the current date in India.
     * @param answer what the server answers to each request.
     */
    private fun show(
        fontScale: Float = 1f,
        today: () -> LocalDate = { TODAY },
        answer: (ExpenseFilter, ExpensePage?) -> ApiResult<ExpensePage>,
    ) {
        expenses.onList = { filter, after ->
            asked += filter to after
            answer(filter, after)
        }
        rule.setContent {
            WithoutKeyboard {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                    TaxiTheme {
                        Box(Modifier.size(360.dp, 740.dp)) {
                            ExpenseListRoute(
                                displayName = "Asha",
                                expenses = expenses,
                                drafts = SavedStateHandle(),
                                onOpen = { tapped += "open $it" },
                                onProfile = { tapped += "profile" },
                                bottomBar = { BottomBar(Tab.EXPENSES, {}) { tapped += "add" } },
                                today = today,
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Taps a text.
     *
     * @param text the whole text.
     * @throws AssertionError if there is no such text.
     */
    private fun tap(text: String) {
        rule.onNodeWithText(text).performClick()
    }

    /**
     * Scrolls the filter screen to a choice and taps it.
     *
     * @param text the name of the period or category.
     * @throws AssertionError if there is no such choice.
     */
    private fun choose(text: String) {
        rule.onNodeWithText(text).performScrollTo().performClick()
    }

    /**
     * Scrolls the list until a text is in it.
     *
     * @param text the whole text.
     * @throws AssertionError if the list has no such text.
     */
    private fun scrollTo(text: String) {
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    /**
     * The totals on the screen are those of the server's answer (LIST-3), written with Indian
     * grouping and with paise hidden when zero (MON-9).
     *
     * @throws AssertionError if another total shows.
     */
    @Test
    fun list3_mon9_theShownTotalsAreThoseOfTheApiAnswer() {
        show { _, _ -> ApiResult.Success(apiJson.decodeFromString<ExpensePage>(API_ANSWER)) }

        rule.onNodeWithText("My expenses").assert(hasText("₹1,23,456.50")).assertIsDisplayed()
        rule.onNodeWithText("Total paid").assert(hasText("₹1,34,567")).assertIsDisplayed()
        rule.onNodeWithText("Pending back").assert(hasText("₹2,930")).assertIsDisplayed()
    }

    /**
     * The three totals stand side by side, each with a third of the width, as in the design.
     *
     * @throws AssertionError if one is on another line or in another place.
     */
    @Test
    fun list3_theTotalsStandInThirds() {
        show { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense())) }

        val (mine, paid, pending) = listOf("My expenses", "Total paid", "Pending back")
            .map { rule.onNodeWithText(it).getUnclippedBoundsInRoot() }

        assertEquals(mine.top, paid.top)
        assertEquals(mine.top, pending.top)
        // 360 dp less the padding of 18 dp on both sides and two gaps of 8 dp, in three.
        val third = (360f - 36f - 16f) / 3
        assertEquals(mine.left.value + third + 8f, paid.left.value, 1f)
        assertEquals(paid.left.value + third + 8f, pending.left.value, 1f)
    }

    /**
     * Totals in crores are whole at the normal text size (MON-9).
     *
     * @throws AssertionError if an amount is broken over two lines.
     */
    @Test
    fun mon9_totalsInCroresStayWholeAtTheNormalSize() {
        showTotals(1f, "12345678.50", "13456789.50")

        assertOneLine("₹1,23,45,678.50")
        assertOneLine("₹1,34,56,789.50")
        assertOneLine("₹2,930")
    }

    /**
     * Totals in lakhs are whole with slightly larger text (UX-2).
     *
     * @throws AssertionError if an amount is broken over two lines.
     */
    @Test
    fun ux2_totalsStayWholeAtFontScale115() {
        showTotals(1.15f, "1234567.50", "1345678.50")

        assertOneLine("₹12,34,567.50")
        assertOneLine("₹13,45,678.50")
        assertOneLine("₹2,930")
    }

    /**
     * Totals in lakhs are whole with larger text (UX-2).
     *
     * @throws AssertionError if an amount is broken over two lines.
     */
    @Test
    fun ux2_totalsStayWholeAtFontScale130() {
        showTotals(1.3f, "123456.50", "134567.50")

        assertOneLine("₹1,23,456.50")
        assertOneLine("₹1,34,567.50")
        assertOneLine("₹2,930")
    }

    /**
     * The app can stay in memory overnight. Coming back to it on another day loads the list again,
     * and "Today" and "Yesterday" count from the new date.
     *
     * @throws AssertionError if the list or its headings stay those of the day before.
     */
    @Test
    fun list1_comingBackOnAnotherDayLoadsTheListAgain() {
        var date = TODAY
        show(today = { date }) { _, _ ->
            ApiResult.Success(madeUpPage(madeUpExpense().copy(date = TODAY)))
        }
        rule.onNodeWithText("Today, Wed").assertIsDisplayed()
        leaveAndComeBack()
        assertEquals(1, asked.size)

        date = TODAY.plusDays(1)
        leaveAndComeBack()

        rule.onNodeWithText("Yesterday, Wed").assertIsDisplayed()
        assertEquals(2, asked.size)
    }

    /**
     * Android can end the app while the date picker is open. The filter screen's choices are gone
     * then, so the picker is not opened again with the next tap.
     *
     * @throws AssertionError if the date picker opens instead of the filter screen.
     */
    @Test
    fun list1_theDatePickerDoesNotOutliveTheFilterScreen() {
        expenses.onList = { _, _ -> ApiResult.Success(madeUpPage()) }
        var models = ViewModelStore()
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            val owner = object : ViewModelStoreOwner {
                override val viewModelStore = models
            }
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                TaxiTheme { ExpenseListRoute(
                    "Asha",
                    expenses,
                    SavedStateHandle(),
                    {},
                    {},
                    {},
                    today = { TODAY },
                ) }
            }
        }
        tap("Current month")
        choose("Custom dates")
        rule.onNodeWithText("Choose a first and a last day").assertIsDisplayed()

        // The saved state comes back, the ViewModels do not.
        models = ViewModelStore()
        restoration.emulateSavedInstanceStateRestore()
        tap("Current month")

        rule.onNodeWithText("Filter expenses").assertIsDisplayed()
    }

    /**
     * Each row shows the user's own expense, the amount paid only when it differs, and what is
     * pending in words. Days are headed by their dates.
     *
     * @throws AssertionError if a row or a day shows something else.
     */
    @Test
    fun list4_theRowsStandUnderTheirDays() {
        show { _, _ -> ApiResult.Success(apiJson.decodeFromString<ExpensePage>(API_ANSWER)) }

        rule.onNodeWithText("Today, Wed").assert(hasText("23")).assert(hasText("Dec"))
        rule.onNodeWithText("Yesterday, Tue").assert(hasText("22"))
        rule.onNodeWithText("Made-up dinner")
            .assert(hasText("Dining, Credit card"))
            .assert(hasText("₹1,000"))
            .assert(hasText("of ₹3,000"))
            .assert(hasText("₹2,000 pending back"))
        scrollTo("Made-up pizza")
        // A day of another year says which one.
        rule.onNodeWithText("Dec 2025").assert(hasText("5")).assert(hasText("Fri"))
        rule.onNodeWithText("Made-up pizza").assert(hasText("of ₹900"))
        rule.onAllNodesWithText("of ₹349").assertCountEquals(0)
    }

    /**
     * Each day is headed with the total that the server sent for it, also when the rows under it
     * add up to something else. TalkBack reads the day and its total together, as a heading.
     *
     * @throws AssertionError if a heading shows another figure, or reads in another order.
     */
    @Test
    fun list5_eachDayShowsTheServersTotal() {
        show { _, _ ->
            ApiResult.Success(apiJson.decodeFromString<ExpensePage>(API_ANSWER_WITH_DAYS))
        }

        // The only row of the day says ₹349.
        assertHeading("Today, Wed", "23", "Dec", "Today, Wed", "₹635.50")
        assertHeading("Yesterday, Tue", "22", "Dec", "Yesterday, Tue", "₹2,640")
        scrollTo("Made-up pizza")
        assertHeading("Fri", "5", "Dec 2025", "Fri", "₹450")
    }

    /**
     * A server from before the day totals sends none, and the days are headed without a figure.
     *
     * @throws AssertionError if a heading has a figure, or the list does not show.
     */
    @Test
    fun list5_anAnswerWithoutDaysShowsNoDayTotal() {
        show { _, _ -> ApiResult.Success(apiJson.decodeFromString<ExpensePage>(API_ANSWER)) }

        assertHeading("Today, Wed", "23", "Dec", "Today, Wed")
        assertHeading("Yesterday, Tue", "22", "Dec", "Yesterday, Tue")
        rule.onNodeWithText("Made-up dinner").assert(hasText("₹1,000"))
    }

    /**
     * A day that two pages share has one heading, which shows the figure of the later page.
     *
     * @throws AssertionError if the day is headed twice, or an old figure stays.
     */
    @Test
    fun list5_aDaySplitOverTwoPagesShowsTheLaterFigure() {
        val first = madeUpPage(
            *page(1..30),
            nextCursor = "made-up-cursor",
            days = listOf(madeUpDayTotal(23, "15500.00")),
        )
        val second = madeUpPage(*page(31..31), days = listOf(madeUpDayTotal(23, "15750.00")))
        show { _, after -> ApiResult.Success(if (after == null) first else second) }
        assertHeading("Today, Wed", "23", "Dec", "Today, Wed", "₹15,500")

        scrollTo("Made-up expense 30")
        rule.waitForIdle()
        scrollTo("Made-up expense 31")
        scrollTo("Today, Wed")

        assertHeading("Today, Wed", "23", "Dec", "Today, Wed", "₹15,750")
        rule.onAllNodesWithText("Today, Wed").assertCountEquals(1)
    }

    /**
     * At the normal text size the total stands at the end of the day's line, as in the design.
     *
     * @throws AssertionError if it is on another line or away from the edge.
     */
    @Test
    fun list5_theDayTotalStandsAtTheEndOfTheLine() {
        showDayTotal(1f, "123456789.50")

        val weekday = boundsOf("Yesterday, Tue")
        val total = boundsOf("₹12,34,56,789.50")

        assertTrue("on the same line", total.top < weekday.bottom && total.bottom > weekday.top)
        // 360 dp less the padding of 18 dp.
        assertEquals(342f, total.right.value, 1f)
        assertOneLine("₹12,34,56,789.50")
    }

    /**
     * A large total with slightly larger text stays whole (UX-2, MON-9).
     *
     * @throws AssertionError if the amount breaks, or leaves the screen.
     */
    @Test
    fun list5_ux2_aLargeDayTotalStaysWholeAtFontScale130() {
        showDayTotal(1.3f, "9876543210.50")

        scrollTo("Yesterday, Tue")

        assertOneLine("₹9,87,65,43,210.50")
        assertTrue(boundsOf("₹9,87,65,43,210.50").right.value <= 342f + 1f)
    }

    /**
     * With the largest text a total that does not fit beside the day goes under the month, and
     * stays whole (UX-2, MON-9).
     *
     * @throws AssertionError if the amount breaks, leaves the screen or stays beside the day.
     */
    @Test
    fun list5_ux2_aLargeDayTotalGoesUnderTheDayAtFontScale200() {
        showDayTotal(2f, "9876543210.50")

        scrollTo("Yesterday, Tue")

        assertOneLine("₹9,87,65,43,210.50")
        val month = boundsOf("Dec")
        val total = boundsOf("₹9,87,65,43,210.50")
        assertTrue("under the month", total.top >= month.bottom)
        assertEquals(month.left.value, total.left.value, 1f)
        assertTrue(total.right.value <= 342f + 1f)
    }

    /**
     * The add button and a row give their callbacks. TalkBack gets a name and a role for them.
     *
     * @throws AssertionError if a tap does nothing or the wrong thing.
     */
    @Test
    fun exp6_theAddButtonAndARowOpenTheForm() {
        show { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense("lunch"))) }

        rule.onNodeWithContentDescription("Add expense")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        tap("Made-up lunch")

        assertEquals(listOf("add", "open lunch"), tapped)
    }

    /**
     * Typing searches, and a cross empties the field (LIST-6).
     *
     * @throws AssertionError if nothing is searched for, or the cross does not clear it.
     */
    @Test
    fun list6_typingSearchesAndTheCrossClears() {
        show { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense())) }
        rule.onAllNodesWithContentDescription("Clear search").assertCountEquals(0)

        rule.onNode(hasSetTextAction()).performTextInput("swiggy")

        awaitSearch("swiggy")
        rule.onNodeWithContentDescription("Clear search").performClick()
        awaitSearch("")
        rule.onNodeWithText("Search expenses").assertIsDisplayed()
    }

    /**
     * The hint goes away when something is typed, so the field needs another name for TalkBack
     * (UX-2).
     *
     * @throws AssertionError if the field with text has no name.
     */
    @Test
    fun ux2_theSearchFieldKeepsItsNameWithText() {
        show { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense())) }

        rule.onNode(hasSetTextAction()).performTextInput("swiggy")

        rule.onNode(hasSetTextAction()).assert(hasContentDescription("Search expenses"))
    }

    /**
     * On a phone with the largest display size the screen is 320 dp wide, less than Material's
     * date picker needs. All its days must still be on the screen (UX-1).
     *
     * @throws AssertionError if a Saturday, the last day of a row, is cut off.
     */
    @Test
    fun ux1_theDatePickerFitsANarrowPhone() {
        rule.setContent {
            TaxiTheme {
                Box(Modifier.size(320.dp, 640.dp)) {
                    DatesScreen(null, null, onChosen = { _, _ -> }, onClose = {})
                }
            }
        }

        // A day is a circle. One that the edge of the picker cuts is narrower than it is high.
        val saturdays = rule.onAllNodes(hasText("Saturday", substring = true) and hasClickAction())
        val days = saturdays.fetchSemanticsNodes()
        assertTrue("No Saturdays found", days.isNotEmpty())
        days.forEach {
            val bounds = it.boundsInRoot
            assertTrue("$bounds", bounds.width >= bounds.height - 1)
        }
        // A tap still reaches the day where it is now drawn.
        saturdays[0].performClick().assertIsSelected()
    }

    /**
     * The range picker keeps its fixed height when it is shrunk, so the calendar and the lower
     * text input both start at the top, and the switch between them stays where it is (UX-1).
     *
     * @throws AssertionError if the switch moves.
     */
    @Test
    fun ux1_theNarrowDatePickerStaysAtTheTopForTextInput() {
        rule.setContent {
            WithoutKeyboard {
                TaxiTheme {
                    Box(Modifier.size(320.dp, 640.dp)) {
                        DatesScreen(null, null, onChosen = { _, _ -> }, onClose = {})
                    }
                }
            }
        }
        fun top(name: String) =
            rule.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot.top
        val before = top("Switch to text input mode")

        rule.onNodeWithContentDescription("Switch to text input mode").performClick()

        assertEquals(before, top("Switch to calendar input mode"), 1f)
    }

    /**
     * The keyboard's Search key searches without waiting.
     *
     * @throws AssertionError if the words are not searched for.
     */
    @Test
    fun list6_theSearchKeySearches() {
        show { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense())) }
        rule.onNode(hasSetTextAction()).performTextInput("swiggy")

        rule.onNode(hasSetTextAction()).performImeAction()

        // Without waiting, which the half second after typing would end too. Only the key takes
        // the cursor away.
        assertEquals("swiggy", asked.last().first.search)
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    /**
     * Nothing found in a period names it and offers to search all time, and then only to clear
     * the search. The filter screen says that the search stays.
     *
     * @throws AssertionError if a message or a choice is missing or wrong.
     */
    @Test
    fun list6_nothingFoundOffersToSearchAllTime() {
        show { filter, _ ->
            ApiResult.Success(
                if (filter.search.isEmpty()) madeUpPage(madeUpExpense()) else madeUpPage(),
            )
        }
        rule.onNode(hasSetTextAction()).performTextInput("geyser")
        awaitSearch("geyser")
        rule.onNodeWithText("Nothing in Current month matches “geyser”.").assertIsDisplayed()

        scrollTo("Search all time")
        tap("Search all time")

        rule.onNodeWithText("Nothing in All time matches “geyser”.").assertIsDisplayed()
        rule.onAllNodesWithText("Search all time").assertCountEquals(0)
        assertEquals(ListPeriod.ALL_TIME, asked.last().first.period)
        tap("All time")
        assertSummary("All categories,", "matching “geyser”")
        tap("Clear")
        assertSummary("All categories,", "matching “geyser”")
        tap("Show expenses")
        scrollTo("Clear search")
        rule.onNodeWithText("Clear search").performClick()
        awaitSearch("")
    }

    /**
     * The filter screen still shows the search when the categories fill their lines (LIST-6).
     *
     * @throws AssertionError if the search is out of sight.
     */
    @Test
    fun list6_manyCategoriesLeaveTheSearchInSight() {
        show { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense())) }
        rule.onNode(hasSetTextAction()).performTextInput("geyser")
        tap("Current month")
        listOf(
            "Groceries", "Dining", "Bills & recharges", "Fuel & transport", "Shopping",
            "Entertainment", "Health", "Insurance", "Education",
        ).forEach(::choose)

        rule.onNodeWithText("matching “geyser”").assertIsDisplayed()
    }

    /**
     * Checks the two texts of the line over "Show expenses".
     *
     * @param chosen the categories.
     * @param search the search.
     * @throws AssertionError if one is not seen.
     */
    private fun assertSummary(chosen: String, search: String) {
        rule.onNodeWithText(chosen).assertIsDisplayed()
        rule.onNodeWithText(search).assertIsDisplayed()
    }

    /**
     * On a low screen, as with an open keyboard, the top of the list scrolls and the field stays
     * where it is, with its cursor.
     *
     * @throws AssertionError if the field scrolls away or loses the focus.
     */
    @Test
    fun list6_theFieldKeepsTheCursorWhenTheScreenBecomesLow() {
        var height by mutableStateOf(740.dp)
        expenses.onList = { _, _ -> ApiResult.Success(madeUpPage(*page(1..30))) }
        rule.setContent {
            WithoutKeyboard {
                TaxiTheme {
                    Box(Modifier.size(360.dp, height)) {
                        ExpenseListRoute(
                    "Asha",
                    expenses,
                    SavedStateHandle(),
                    {},
                    {},
                    {},
                    today = { TODAY },
                )
                    }
                }
            }
        }
        rule.onNode(hasSetTextAction()).performClick()

        height = 400.dp

        rule.onNode(hasSetTextAction()).assertIsFocused().assertIsDisplayed()
        scrollTo("Made-up expense 20")
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    /**
     * Waits until the list was asked for with these words, which is half a second after typing.
     *
     * @param words the search.
     * @throws androidx.compose.ui.test.ComposeTimeoutException if it is not.
     */
    private fun awaitSearch(words: String) {
        rule.waitUntil(5_000) { asked.last().first.search == words }
        rule.waitForIdle()
    }

    /**
     * The filter offers these six periods, from top to bottom, and the list opens on the current
     * month (LIST-1).
     *
     * @throws AssertionError if a period is missing, extra or out of order.
     */
    @Test
    fun list1_offersTheSixPeriodsInOrder() {
        show { _, _ -> ApiResult.Success(madeUpPage()) }

        tap("Current month")

        val names = listOf(
            "Current month",
            "Previous month",
            "Current year",
            "Previous year",
            "All time",
            "Custom dates",
        )
        val radios = rule.onAllNodes(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton),
        )
        radios.assertCountEquals(names.size)
        names.forEachIndexed { index, name -> radios[index].assert(hasText(name)) }
        rule.onNodeWithText("Current month").assertIsSelected()
        names.drop(1).forEach { rule.onNodeWithText(it).assertIsNotSelected() }
        assertEquals(ExpenseFilter(), asked.single().first)
    }

    /**
     * The previous month is asked for by name, so that the server works out its days, and the list
     * then says which period it shows.
     *
     * @throws AssertionError if another filter is asked for.
     */
    @Test
    fun list1_thePreviousMonthIsAskedFor() {
        show { _, _ -> ApiResult.Success(madeUpPage()) }

        tap("Current month")
        choose("Previous month")
        tap("Show expenses")

        assertEquals(ExpenseFilter(ListPeriod.PREVIOUS_MONTH), asked.last().first)
        rule.onNodeWithText("Previous month").assertIsDisplayed()
    }

    /**
     * A period and several categories are asked for together, and the list then shows that
     * answer's totals.
     *
     * @throws AssertionError if the request or what shows is wrong.
     */
    @Test
    fun list2_aPeriodAndCategoriesAreCombined() {
        show { filter, _ ->
            ApiResult.Success(madeUpPage(mine = if (filter == ExpenseFilter()) "100.00" else "200.00"))
        }

        tap("All categories")
        choose("Previous year")
        choose("Dining")
        choose("Health")
        choose("Travel")
        choose("Travel")
        rule.onNodeWithText("Dining, Health").assertIsDisplayed()
        assertEquals(1, asked.size)
        tap("Show expenses")

        assertEquals(
            ExpenseFilter(ListPeriod.LAST_YEAR, setOf(Category.DINING, Category.HEALTH)),
            asked.last().first,
        )
        rule.onNodeWithText("Previous year").assertIsDisplayed()
        rule.onNodeWithText("2 categories").assertIsDisplayed()
        rule.onNodeWithText("My expenses").assert(hasText("₹200"))
    }

    /**
     * Education can be chosen in the filter, and the list asks for it.
     *
     * @throws AssertionError if it is missing or another filter is asked for.
     */
    @Test
    fun list2_educationCanBeFiltered() {
        show { _, _ -> ApiResult.Success(madeUpPage()) }

        tap("All categories")
        choose("Education")
        tap("Show expenses")

        assertEquals(ExpenseFilter(categories = setOf(Category.EDUCATION)), asked.last().first)
        rule.onNodeWithText("Education").assertIsDisplayed()
    }

    /**
     * The filter screen starts with what the list shows. "Clear" unchecks it, and the back button
     * leaves the list as it was.
     *
     * @throws AssertionError if the choice is lost, or the list changes.
     */
    @Test
    fun list2_clearAndBackLeaveTheListUntilShowExpenses() {
        show { _, _ -> ApiResult.Success(madeUpPage()) }
        tap("All categories")
        choose("Dining")
        tap("Show expenses")
        tap("Dining")
        // The line over "Show expenses" says "Dining" too, so the checkbox is meant here.
        val dining = hasText("Dining") and isToggleable()
        rule.onNode(dining).assertIsOn()

        tap("Clear")
        rule.onNode(dining).assertIsOff()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.onNodeWithText("Dining").assertIsDisplayed()
        rule.onNode(listTitle).assertIsDisplayed()
        assertEquals(2, asked.size)
    }

    /**
     * Custom dates are chosen with the date picker, shown in words and asked for. The button waits
     * for both days and says so.
     *
     * @throws AssertionError if another filter is asked for.
     */
    @Test
    fun list1_customDatesAreChosenWithTheDatePicker() {
        show { _, _ -> ApiResult.Success(madeUpPage()) }
        // The picker opens on the month of the phone's date.
        val first = LocalDate.now().withDayOfMonth(1)
        val second = first.plusDays(1)
        val day = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)

        tap("Current month")
        choose("Custom dates")
        rule.onNodeWithText("Choose a first and a last day").assertIsNotEnabled()
        rule.onNodeWithText(day.format(first), substring = true).performClick()
        rule.onNodeWithText("Choose a first and a last day").assertIsNotEnabled()
        rule.onNodeWithText("From ${datesText(first, first)}").assertIsDisplayed()
        rule.onNodeWithText(day.format(second), substring = true).performClick()
        rule.onNodeWithText(datesText(first, second)).assertIsDisplayed()
        tap("Use these dates")
        rule.onNodeWithText("Custom dates").assertIsSelected()
        rule.onNodeWithText("All categories, ${datesText(first, second)}").assertIsDisplayed()
        tap("Show expenses")

        assertEquals(
            ExpenseFilter(ListPeriod.CUSTOM, from = first, to = second),
            asked.last().first,
        )
        rule.onNodeWithText(datesText(first, second)).assertIsDisplayed()
    }

    /**
     * The dates can also be typed, with the picker's text fields.
     *
     * @throws AssertionError if the fields do not show.
     */
    @Test
    fun list1_customDatesCanAlsoBeTyped() {
        show { _, _ -> ApiResult.Success(madeUpPage()) }
        tap("Current month")
        choose("Custom dates")

        rule.onNodeWithContentDescription("Switch to text input mode").performClick()

        rule.onNodeWithText("Start date", substring = true).assertIsDisplayed()
        rule.onNodeWithText("End date", substring = true).assertIsDisplayed()
    }

    /**
     * Closing the date picker keeps the period that was chosen before.
     *
     * @throws AssertionError if the period changes.
     */
    @Test
    fun list1_closingTheDatePickerKeepsThePeriod() {
        show { _, _ -> ApiResult.Success(madeUpPage()) }

        tap("Current month")
        choose("Custom dates")
        rule.onNodeWithContentDescription("Close").performClick()

        rule.onNodeWithText("Current month").assertIsSelected()
        rule.onNodeWithText("Custom dates").assertIsNotSelected()
    }

    /**
     * A filtered list without results says so and offers to clear the filters.
     *
     * @throws AssertionError if the message or the button is wrong.
     */
    @Test
    fun list2_anEmptyResultOffersToClearTheFilters() {
        show { filter, _ ->
            ApiResult.Success(
                if (filter == ExpenseFilter()) madeUpPage(madeUpExpense()) else madeUpPage(),
            )
        }
        tap("All categories")
        choose("Travel")
        tap("Show expenses")
        rule.onNodeWithText("No expenses found").assertIsDisplayed()

        tap("Clear filters")

        rule.onNodeWithText("Made-up lunch").assertIsDisplayed()
        rule.onNodeWithText("All categories").assertIsDisplayed()
        assertEquals(ExpenseFilter(), asked.last().first)
    }

    /**
     * A month without expenses says so, with no filters to clear.
     *
     * @throws AssertionError if the message is wrong or there is a button for filters.
     */
    @Test
    fun list1_anEmptyMonthSaysSo() {
        show { _, _ -> ApiResult.Success(madeUpPage()) }

        rule.onNodeWithText("No expenses this month").assertIsDisplayed()
        rule.onAllNodesWithText("Clear filters").assertCountEquals(0)
    }

    /**
     * Without a connection the list says so, and Retry loads it.
     *
     * @throws AssertionError if the message or the retry is missing.
     */
    @Test
    fun app3_withoutAConnectionRetryLoadsTheList() {
        var online = false
        show { _, _ ->
            if (online) {
                ApiResult.Success(madeUpPage(madeUpExpense()))
            } else {
                ApiResult.Failure(ApiFailure.NoConnection)
            }
        }
        rule.onNodeWithText("No connection").assertIsDisplayed()

        online = true
        tap("Retry")

        rule.onNodeWithText("Made-up lunch").assertIsDisplayed()
    }

    /**
     * While the answer is on its way, a spinner shows and no totals.
     *
     * @throws AssertionError if there is no spinner.
     */
    @Test
    fun list4_aSpinnerShowsWhileTheListLoads() {
        expenses.onList = { _, _ -> awaitCancellation() }
        rule.setContent {
            TaxiTheme { ExpenseListRoute(
                    "Asha",
                    expenses,
                    SavedStateHandle(),
                    {},
                    {},
                    {},
                    today = { TODAY },
                ) }
        }

        rule.onNodeWithContentDescription("Loading").assertIsDisplayed()
        rule.onAllNodesWithText("My expenses").assertCountEquals(0)
    }

    /**
     * Scrolling to the end loads the next page, asked for with the page before.
     *
     * @throws AssertionError if the next page is not asked for or not shown.
     */
    @Test
    fun list4_moreLoadsOnScrolling() {
        val first = madeUpPage(*page(1..30), nextCursor = "made-up-cursor")
        show { _, after -> ApiResult.Success(if (after == null) first else madeUpPage(*page(31..31))) }
        assertEquals(1, asked.size)

        scrollTo("Made-up expense 30")
        rule.waitForIdle()
        scrollTo("Made-up expense 31")

        assertEquals(listOf(ExpenseFilter() to null, ExpenseFilter() to first), asked)
    }

    /**
     * A next page that fails says why at the end of the list, and Retry loads it.
     *
     * @throws AssertionError if the message or the retry is missing.
     */
    @Test
    fun list4_aFailedNextPageCanBeRetried() {
        var online = false
        show { _, after ->
            when {
                after == null ->
                    ApiResult.Success(madeUpPage(*page(1..3), nextCursor = "made-up-cursor"))
                online -> ApiResult.Success(madeUpPage(*page(4..4)))
                else -> ApiResult.Failure(ApiFailure.NoConnection)
            }
        }
        scrollTo("No connection. More expenses were not loaded.")
        rule.onNodeWithText("Made-up expense 1").assertExists()

        online = true
        scrollTo("Retry")
        tap("Retry")

        scrollTo("Made-up expense 4")
        rule.onAllNodesWithText("Retry").assertCountEquals(0)
    }

    /**
     * With the largest text everything can still be reached, on the list and the filter screen.
     *
     * @throws AssertionError if something cannot be scrolled to or tapped.
     */
    @Test
    fun list2_theLargestTextKeepsEverythingWithinReach() {
        show(fontScale = 2f) { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense())) }
        scrollTo("Made-up lunch")
        scrollTo("All categories")
        rule.onAllNodesWithContentDescription("Add expense").assertCountEquals(1)

        tap("All categories")
        choose("Other")
        tap("Show expenses")

        assertEquals(setOf(Category.OTHER), asked.last().first.categories)
    }

    /**
     * The button beside the search field is large enough to tap, says the order, and opens a menu
     * with the four orders, of which the current one is marked.
     *
     * @throws AssertionError if the button or the menu is wrong.
     */
    @Test
    fun list7_ux2_theSortButtonOffersTheFourOrders() {
        show { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense())) }
        rule.onNodeWithContentDescription("Sort: Newest first")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        rule.onNodeWithText("Newest first").assertIsSelected()
        rule.onNodeWithText("Oldest first").assertIsNotSelected()
        rule.onNodeWithText("Highest amount first").assertIsNotSelected()
        rule.onNodeWithText("Lowest amount first").assertIsNotSelected()
        listOf("Newest first", "Oldest first", "Highest amount first", "Lowest amount first")
            .map { boundsOf(it).top }
            .zipWithNext()
            .forEach { (above, below) -> assertTrue(above < below) }
    }

    /**
     * Choosing an order closes the menu, asks for the first page in it and says it on the button.
     *
     * @throws AssertionError if the order is not asked for or not marked.
     */
    @Test
    fun list7_choosingAnOrderLoadsTheListInIt() {
        show { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense())) }

        chooseOrder("Newest first", "Lowest amount first")

        assertEquals(ExpenseSort.AMOUNT_LOW, expenses.sorts.last())
        assertEquals(ExpenseFilter() to null, asked.last())
        rule.onAllNodesWithText("Newest first").assertCountEquals(0)
        rule.onNodeWithContentDescription("Sort: Lowest amount first")
            .assertContentDescriptionEquals("Sort: Lowest amount first")
            .performClick()
        rule.onNodeWithText("Lowest amount first").assertIsSelected()
        rule.onNodeWithText("Newest first").assertIsNotSelected()
    }

    /**
     * Ordered by amount, the list has no days, and each row says its date, with the year for
     * another year. TalkBack reads it as part of the row.
     *
     * @throws AssertionError if a day is headed, or a row lacks its date.
     */
    @Test
    fun list7_anOrderByAmountDatesEachRowAndHasNoDays() {
        show { _, _ ->
            val answer = apiJson.decodeFromString<ExpensePage>(API_ANSWER_WITH_DAYS)
            val byAmount = expenses.sorts.last().byAmount
            ApiResult.Success(if (byAmount) answer.copy(days = emptyList()) else answer)
        }

        chooseOrder("Newest first", "Highest amount first")

        rule.onNodeWithText("Made-up dinner")
            .assert(hasText("22 Dec, Dining, Credit card"))
        scrollTo("Made-up pizza")
        rule.onNodeWithText("Made-up pizza")
            .assert(hasText("5 Dec 2025, Dining, Cash"))
        rule.onAllNodesWithText("Today, Wed").assertCountEquals(0)
        rule.onAllNodesWithText("Yesterday, Tue").assertCountEquals(0)
    }

    /**
     * Oldest first keeps the day headings, with the oldest day first, and the rows do not say
     * their dates.
     *
     * @throws AssertionError if the days stand in another order, or a row has a date.
     */
    @Test
    fun list7_list5_oldestFirstKeepsTheDays() {
        val old = madeUpExpense("old").copy(date = TODAY.minusDays(1), description = "Made-up tea")
        val new = madeUpExpense("new").copy(date = TODAY, description = "Made-up taxi")
        show { _, _ ->
            ApiResult.Success(
                madeUpPage(
                    *if (expenses.sorts.last() == ExpenseSort.OLDEST) arrayOf(old, new)
                    else arrayOf(new, old),
                ),
            )
        }

        chooseOrder("Newest first", "Oldest first")

        assertTrue(boundsOf("Yesterday, Tue").top < boundsOf("Today, Wed").top)
        rule.onAllNodesWithText("23 Dec, Other, UPI").assertCountEquals(0)
    }

    /**
     * Another order is shown from the top, also when the list was scrolled down.
     *
     * @throws AssertionError if the first row is not in sight.
     */
    @Test
    fun list7_anotherOrderStartsAtTheTop() {
        show { _, _ -> ApiResult.Success(madeUpPage(*page(1..30))) }
        scrollTo("Made-up expense 30")

        chooseOrder("Newest first", "Highest amount first")

        rule.onNodeWithText("Made-up expense 1").assertIsDisplayed()
    }

    /**
     * With the largest text every order can still be chosen.
     *
     * @throws AssertionError if an order cannot be tapped.
     */
    @Test
    fun list7_ux1_theLargestTextKeepsTheMenuWithinReach() {
        show(fontScale = 2f) { _, _ -> ApiResult.Success(madeUpPage(madeUpExpense())) }

        chooseOrder("Newest first", "Lowest amount first")

        assertEquals(ExpenseSort.AMOUNT_LOW, expenses.sorts.last())
    }

    /**
     * Opens the menu of the orders and taps one.
     *
     * @param current the order of the list, which the button says.
     * @param wanted the order to choose.
     * @throws AssertionError if there is no such button or order.
     */
    private fun chooseOrder(current: String, wanted: String) {
        rule.onNodeWithContentDescription("Sort: $current").performClick()
        rule.onNodeWithText(wanted).performClick()
        rule.waitForIdle()
    }

    /**
     * Shows the list with totals of the test's choice, and ₹2,930 pending back.
     *
     * Throws no exceptions.
     *
     * @param fontScale text size setting of the phone.
     * @param mine the total of "My expenses".
     * @param paid the total of "Total paid".
     */
    private fun showTotals(fontScale: Float, mine: String, paid: String) {
        val totals = ExpenseTotals(BigDecimal(mine), BigDecimal(paid), BigDecimal("2930.00"))
        show(fontScale) { _, _ ->
            ApiResult.Success(madeUpPage(madeUpExpense()).copy(totals = totals))
        }
    }

    /**
     * Shows one expense of yesterday under a day total of the test's choice.
     *
     * Throws no exceptions.
     *
     * @param fontScale text size setting of the phone.
     * @param total the day total that the server sends.
     */
    private fun showDayTotal(fontScale: Float, total: String) {
        show(fontScale) { _, _ ->
            ApiResult.Success(
                madeUpPage(
                    madeUpExpense().copy(date = TODAY.minusDays(1)),
                    days = listOf(madeUpDayTotal(22, total)),
                ),
            )
        }
    }

    /**
     * Checks that a day is a heading, and what TalkBack reads for it.
     *
     * @param part one of its texts, to find it by.
     * @param texts all its texts, in order.
     * @throws AssertionError if there is no such heading, or it has other texts.
     */
    private fun assertHeading(part: String, vararg texts: String) {
        val node = rule.onNodeWithText(part)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .fetchSemanticsNode()
        assertEquals(texts.toList(), node.config[SemanticsProperties.Text].map { it.text })
    }

    /**
     * Where one text stands, apart from what it is merged with.
     *
     * @param text the whole text.
     * @return its bounds.
     * @throws AssertionError if it is not there once.
     */
    private fun boundsOf(text: String) =
        rule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    /**
     * Checks that a text is laid out on one line.
     *
     * @param text the whole text.
     * @throws AssertionError if it is not there once, or takes more lines.
     */
    private fun assertOneLine(text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        // The unmerged tree has the amount's own text, without the name of its total.
        rule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(text, 1, layouts.single().lineCount)
    }

    /**
     * Puts the app into the background and brings it back.
     *
     * Throws no exceptions.
     */
    private fun leaveAndComeBack() {
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
    }

    /**
     * Makes expenses with numbers in their descriptions, for pages.
     *
     * Throws no exceptions.
     *
     * @param numbers their numbers.
     * @return the expenses, all of today.
     */
    private fun page(numbers: IntRange) = numbers.map {
        madeUpExpense("made-up-$it").copy(date = TODAY, description = "Made-up expense $it")
    }.toTypedArray()
}
