package io.github.rj_4.spendcairn.ui.signedin

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakeProfileRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.SummaryFilter
import io.github.rj_4.spendcairn.data.SummaryPeriod
import io.github.rj_4.spendcairn.data.madeUpBreakdown
import io.github.rj_4.spendcairn.data.madeUpExpense
import io.github.rj_4.spendcairn.data.madeUpPage
import io.github.rj_4.spendcairn.data.madeUpSummary
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.expense.EXPENSES_TABS_TAG
import io.github.rj_4.spendcairn.ui.listTitle
import io.github.rj_4.spendcairn.ui.noDeletion
import io.github.rj_4.spendcairn.ui.openExpenses
import io.github.rj_4.spendcairn.ui.tab
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** Tests the main screens together: the bottom bar, Back, and a tap on a category. */
class HomeAndListTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()

    /** Saved state, which outlives a turned phone as in the app. */
    private val drafts = SavedStateHandle()

    /** Every filter that the list asked for. */
    private val listed = mutableListOf<ExpenseFilter>()

    /** Every period that Home asked for. */
    private val summaries = mutableListOf<SummaryFilter>()

    private val screen: @Composable () -> Unit = {
        WithoutKeyboard {
            TaxiTheme {
                SignedInScreen("Asha", expenses, FakeProfileRepository(), FakeCollectionRepository(expenses), drafts, "1.0.0", {}, noDeletion())
            }
        }
    }

    /** Lets the server answer both screens. Throws no exceptions. */
    @Before
    fun answer() {
        expenses.onSummary = { filter ->
            summaries += filter
            ApiResult.Success(madeUpSummary())
        }
        expenses.onList = { filter, _ ->
            listed += filter
            ApiResult.Success(madeUpPage(madeUpExpense()))
        }
    }

    /**
     * Taps the row of a category's stone on Home.
     *
     * @param name the category's name.
     * @throws AssertionError if there is no such stone.
     */
    private fun tapStone(name: String) {
        rule.onNode(hasText(name) and hasClickAction()).performScrollTo().performClick()
    }

    /**
     * Presses the phone's back button.
     *
     * Throws no exceptions.
     */
    private fun back() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    /**
     * The app opens on Home and asks for no list. The bar goes to the list and back.
     *
     * @throws AssertionError if another screen shows.
     */
    @Test
    fun home1_theAppOpensOnHomeAndTheBarSwitches() {
        rule.setContent(screen)

        rule.onNode(tab("Home")).assertIsSelected()
        rule.onNodeWithText("December 2026").assertIsDisplayed()
        assertEquals(emptyList<ExpenseFilter>(), listed)

        rule.openExpenses()
        rule.onNode(listTitle).assertIsDisplayed()
        rule.onNode(tab("Expenses")).assertIsSelected()
        rule.onNode(tab("Home")).performClick()

        rule.onNodeWithText("December 2026").assertIsDisplayed()
    }

    /**
     * The Expenses page has two tabs. On the collections the add button adds a collection, the
     * chosen tab stays over a visit to Home, and a stone of Home goes to the list.
     *
     * @throws AssertionError if the button or the tab is wrong.
     */
    @Test
    fun col4_theCollectionsTabChangesTheAddButton() {
        rule.setContent(screen)
        rule.openExpenses()

        rule.onNodeWithText("Collections").performClick()

        rule.onNode(hasText("Collections") and isHeading()).assertIsSelected()
        rule.onNodeWithContentDescription("New collection").performClick()
        rule.onAllNodesWithText("Save expense").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Add expense").assertCountEquals(0)
        // The screen of the new collection covers the bar.
        rule.onNodeWithContentDescription("Close").performClick()
        rule.onNode(tab("Home")).performClick()
        rule.onNodeWithContentDescription("Add expense").assertIsDisplayed()
        rule.openExpenses()
        rule.onNodeWithContentDescription("New collection").assertIsDisplayed()

        rule.onNode(hasText("Expenses") and hasAnyAncestor(hasTestTag(EXPENSES_TABS_TAG)))
            .performClick()
        rule.onNode(listTitle).assertIsDisplayed()
        rule.onNodeWithContentDescription("Add expense").assertIsDisplayed()
        rule.onNodeWithText("Collections").performClick()
        rule.onNode(tab("Home")).performClick()
        tapStone("Groceries")
        rule.onNode(listTitle).assertIsDisplayed()
    }

    /**
     * The bar goes to Analysis, and Back from there to Home.
     *
     * @throws AssertionError if another screen shows.
     */
    @Test
    fun ana1_theBarOpensAnalysisAndBackGoesHome() {
        expenses.onBreakdown = { ApiResult.Success(madeUpBreakdown()) }
        rule.setContent(screen)

        rule.onNode(tab("Analysis")).performClick()
        rule.onNode(tab("Analysis")).assertIsSelected()
        rule.onNodeWithText("Breakdown").assertIsDisplayed()
        back()

        rule.onNode(tab("Home")).assertIsSelected()
        rule.onNodeWithText("December 2026").assertIsDisplayed()
    }

    /**
     * The bar goes to Chat, which says that it is coming. The add button opens the form from
     * there too, and Back goes to Home.
     *
     * @throws AssertionError if another screen shows.
     */
    @Test
    fun chat1_theBarOpensChatWhichIsComingSoon() {
        rule.setContent(screen)

        rule.onNode(tab("Chat")).performClick()
        rule.onNode(tab("Chat")).assertIsSelected()
        rule.onNode(hasText("Chat") and isHeading()).assertIsDisplayed()
        rule.onNodeWithText("Coming soon").assertIsDisplayed()
        rule.onNodeWithContentDescription("Profile").assertIsDisplayed()

        rule.onNodeWithContentDescription("Add expense").performClick()
        rule.onNodeWithText("Save expense").assertIsDisplayed()
        back()
        rule.onNodeWithText("Coming soon").assertIsDisplayed()
        back()

        rule.onNode(tab("Home")).assertIsSelected()
    }

    /**
     * On a narrow phone with the largest font, no word of the bar breaks. The chosen word is
     * bold, so the longest one is chosen.
     *
     * @throws AssertionError if one takes two lines.
     */
    @Test
    fun ux1_theWordsOfTheBarStayOnOneLine() {
        rule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
            ) {
                TaxiTheme {
                    Box(Modifier.requiredWidth(320.dp)) { BottomBar(Tab.EXPENSES, {}) {} }
                }
            }
        }

        listOf("Home", "Expenses", "Analysis", "Chat").forEach { word ->
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(word, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(word, 1, layouts.single().lineCount)
        }
    }

    /**
     * Back on the list goes to Home, after it has closed the list's filter screen.
     *
     * @throws AssertionError if Back does something else.
     */
    @Test
    fun home1_backOnTheListGoesHome() {
        rule.setContent(screen)
        rule.openExpenses()
        rule.onNodeWithText("All categories").performClick()
        rule.onNodeWithText("Show expenses").assertIsDisplayed()

        back()
        rule.onNode(listTitle).assertIsDisplayed()
        back()

        rule.onNode(tab("Home")).assertIsSelected()
        rule.onNodeWithText("December 2026").assertIsDisplayed()
    }

    /**
     * The add button of the bar opens the form over either screen, which comes back after it.
     *
     * @throws AssertionError if the form or the screen is missing.
     */
    @Test
    fun exp1_theAddButtonOpensTheFormOverEitherScreen() {
        rule.setContent(screen)

        rule.onNodeWithContentDescription("Add expense").performClick()
        rule.onNodeWithText("Save expense").assertIsDisplayed()
        back()
        rule.onNode(tab("Home")).assertIsSelected()

        rule.openExpenses()
        rule.onNodeWithContentDescription("Add expense").performClick()
        rule.onNodeWithText("Save expense").assertIsDisplayed()
        back()

        rule.onNode(listTitle).assertIsDisplayed()
    }

    /**
     * A tap on a category opens the list with the current month and that category, and nothing
     * else is asked for. So does a second tap on another one, when the list exists already.
     *
     * @throws AssertionError if the list asks for something else.
     */
    @Test
    fun home5_tappingACategoryOpensTheListWithItAndTheSamePeriod() {
        rule.setContent(screen)

        tapStone("Groceries")

        rule.onNode(listTitle).assertIsDisplayed()
        rule.onNodeWithText("December 2026").assertIsDisplayed()
        rule.onNodeWithText("Groceries").assertIsDisplayed()
        val groceries = ExpenseFilter(ListPeriod.CURRENT_MONTH, setOf(Category.GROCERIES))
        assertEquals(listOf(groceries), listed)

        back()
        tapStone("Other")

        rule.onNode(listTitle).assertIsDisplayed()
        val other = ExpenseFilter(ListPeriod.CURRENT_MONTH, setOf(Category.OTHER))
        assertEquals(listOf(groceries, other), listed)
    }

    /**
     * From an earlier month the list opens on that month. Back returns to Home, which still shows
     * it.
     *
     * @throws AssertionError if the period is wrong.
     */
    @Test
    fun home5_anEarlierMonthOpensTheListOnThatMonth() {
        val november = madeUpSummary().copy(
            from = LocalDate.of(2026, 11, 1),
            to = LocalDate.of(2026, 11, 30),
        )
        expenses.onSummary = { filter ->
            summaries += filter
            ApiResult.Success(if (filter.back == 1) november else madeUpSummary())
        }
        rule.setContent(screen)
        rule.onNodeWithContentDescription("Previous period").performClick()

        tapStone("Groceries")

        assertEquals(
            listOf(
                ExpenseFilter(
                    ListPeriod.CURRENT_MONTH,
                    setOf(Category.GROCERIES),
                    back = 1,
                ),
            ),
            listed,
        )
        rule.onNodeWithContentDescription("Next period").assertIsEnabled()

        back()

        rule.onNodeWithText("November 2026").assertIsDisplayed()
        assertEquals(SummaryFilter(SummaryPeriod.CURRENT_MONTH, back = 1), summaries.last())
        assertEquals(2, summaries.size)
    }

    /**
     * From "All time" the list opens on "All time" with that category.
     *
     * @throws AssertionError if the list gets another period.
     */
    @Test
    fun home5_allTimeOpensTheListOnAllTime() {
        rule.setContent(screen)
        rule.onNodeWithText("December 2026").performClick()
        rule.onNode(hasText("All time") and isSelectable()).performClick()

        tapStone("Groceries")

        assertEquals(
            listOf(ExpenseFilter(ListPeriod.ALL_TIME, setOf(Category.GROCERIES))),
            listed,
        )
        rule.onNodeWithText("All time").assertIsDisplayed()
    }

    /**
     * The chosen screen stays when the screen is made again, as when the phone is turned.
     *
     * @throws AssertionError if Home comes back.
     */
    @Test
    fun app3_theListStaysWhenTheScreenIsTurned() {
        rule.setContent(screen)
        rule.openExpenses()
        rule.waitForIdle()

        rule.activityRule.scenario.recreate()
        rule.activityRule.scenario.onActivity { it.setContent(content = screen) }

        rule.onNode(listTitle).assertIsDisplayed()
    }
}
