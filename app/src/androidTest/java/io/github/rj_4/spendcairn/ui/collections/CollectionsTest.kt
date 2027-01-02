package io.github.rj_4.spendcairn.ui.collections

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.data.madeUpExpense
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The date that the tests take for today. */
private val TODAY = LocalDate.of(2026, 12, 23)

/** Tests the list of collections as a user sees it, with collections stored in the fake server. */
class CollectionsTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()
    private val repository = FakeCollectionRepository(expenses)
    private val stored = StoredExpenses(expenses)
    private val collections = StoredCollections(repository, stored)

    /** What the row taps and the tab asked for. */
    private val tapped = mutableListOf<String>()

    /** Stores two expenses of two years. Throws no exceptions. */
    @Before
    fun store() {
        listOf("old" to LocalDate.of(2025, 11, 3), "new" to LocalDate.of(2026, 10, 12))
            .forEach { (id, date) ->
                stored.stored[id] = madeUpExpense(id)
                    .copy(date = date, myExpenseAmount = BigDecimal("100.00"))
            }
    }

    /**
     * Shows the tab.
     *
     * Throws no exceptions.
     *
     * @param fontScale the size of the text.
     */
    private fun show(fontScale: Float = 1f) {
        rule.setContent {
            WithoutKeyboard {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    TaxiTheme {
                        CollectionsRoute(
                            displayName = "Asha",
                            collections = repository,
                            drafts = SavedStateHandle(),
                            onOpen = { tapped += "open $it" },
                            onShowExpenses = { tapped += "expenses" },
                            onProfile = { tapped += "profile" },
                            bottomBar = {},
                            today = { TODAY },
                        )
                    }
                }
            }
        }
    }

    /**
     * All time separates the collections by year, the empty ones on top, and a row opens with
     * a tap.
     *
     * @throws AssertionError if a heading, row or count is missing or out of order.
     */
    @Test
    fun col7_allTimeIsSeparatedByYear() {
        val trip = collections.put("Made-up trip", expenseIds = arrayOf("new"))
        collections.put("Made-up move", expenseIds = arrayOf("old"))
        collections.put("Made-up empty")
        show()

        val tops = listOf("Made-up empty", "2026", "Made-up trip", "2025", "Made-up move")
            .map { rule.onNodeWithText(it, substring = true).getUnclippedBoundsInRoot().top }
        tops.zipWithNext().forEach { (above, below) -> assertTrue("$tops", above < below) }
        rule.onNode(hasText("2026") and isHeading()).assert(hasText("1 collection"))
        rule.onNodeWithText("No expenses yet").assertIsDisplayed()
        rule.onNodeWithText("12 Oct, 1 expense").assertIsDisplayed()
        rule.onNodeWithText("Made-up trip")
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        assertEquals(listOf("open ${trip.id}"), tapped)
    }

    /**
     * A year from the panel lists its collections, shows the part in it, and has arrows.
     *
     * @throws AssertionError if the period, part or arrows are wrong.
     */
    @Test
    fun col5_col6_aYearShowsThePartInIt() {
        collections.put("Made-up both", expenseIds = arrayOf("old", "new"))
        show()

        rule.onNodeWithText("All time").performClick()
        listOf("Year", "Custom", "All time").forEach {
            rule.onNode(hasText(it) and isSelectable()).assertIsDisplayed()
        }
        rule.onAllNodesWithText("Month").assertCountEquals(0)
        rule.onNode(hasText("Year") and isSelectable()).performClick()
        rule.onNodeWithContentDescription("2026").performClick()

        rule.onNodeWithText("₹100 in 2026").assertIsDisplayed()
        rule.onNodeWithText("₹200").assertIsDisplayed()
        rule.onNodeWithContentDescription("Next period").assertIsDisplayed()
        rule.onNodeWithContentDescription("Previous period").performClick()
        rule.onNodeWithText("₹100 in 2025").assertIsDisplayed()
    }

    /**
     * The sort button is large enough, says the order and offers the four orders. An order by
     * amount has no years.
     *
     * @throws AssertionError if the button, the panel or the list is wrong.
     */
    @Test
    fun col7_col8_ux2_theSortButtonOffersTheOrders() {
        collections.put("Made-up trip", expenseIds = arrayOf("new"))
        show()

        rule.onNodeWithContentDescription("Sort: Newest first")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        rule.onNodeWithText("Sort collections").assertIsDisplayed()
        rule.onNodeWithText("Newest first").assertIsSelected()
        rule.onNodeWithText("Highest amount first").performClick()

        assertEquals(ExpenseSort.AMOUNT_HIGH, collections.sorts.last())
        rule.onNodeWithContentDescription("Sort: Highest amount first").assertIsDisplayed()
        rule.onAllNodes(hasText("2026") and isHeading()).assertCountEquals(0)
    }

    /**
     * The search covers the tabs, says how many match, and closing it brings everything back.
     *
     * @throws AssertionError if the search or the box is wrong.
     */
    @Test
    fun col9_searchSaysHowManyMatch() {
        collections.put("Made-up trip", expenseIds = arrayOf("new"))
        collections.put("Made-up move", expenseIds = arrayOf("old"))
        show()

        rule.onNodeWithContentDescription("Search collections").performClick()
        rule.onAllNodesWithText("Expenses").assertCountEquals(0)
        rule.onNode(hasSetTextAction()).performTextInput("trip")
        rule.waitUntil(5_000) { collections.filters.last().search == "trip" }

        rule.onNodeWithText("1 collection matches").assertIsDisplayed()
        rule.onAllNodesWithText("Made-up move").assertCountEquals(0)
        rule.onNodeWithContentDescription("Close search").performClick()
        rule.waitUntil(5_000) { collections.filters.last().search == "" }
        rule.onNodeWithText("Made-up move").assertIsDisplayed()
    }

    /**
     * Without collections the tab says how to start, and an empty year offers all time.
     *
     * @throws AssertionError if a message or the button is missing.
     */
    @Test
    fun col7_anEmptyListSaysWhy() {
        show()

        rule.onNodeWithText("No collections yet").assertIsDisplayed()
        rule.onNodeWithText("All time").performClick()
        rule.onNode(hasText("Year") and isSelectable()).performClick()
        rule.onNodeWithContentDescription("2026").performClick()

        rule.onNodeWithText("No collection has an expense in 2026.").assertIsDisplayed()
        rule.onNodeWithText("Show all time").performClick()
        rule.onNodeWithText("No collections yet").assertIsDisplayed()
    }

    /**
     * A failed list says why, Retry loads it, and the Expenses tab can be tapped.
     *
     * @throws AssertionError if the message, the retry or the tab does not work.
     */
    @Test
    fun col4_aFailureCanBeRetried() {
        val answers = repository.onList
        var online = false
        repository.onList = { filter, sort ->
            if (online) answers(filter, sort) else ApiResult.Failure(ApiFailure.NoConnection)
        }
        show()
        rule.onNodeWithText("Retry").assertIsDisplayed()

        online = true
        rule.onNodeWithText("Retry").performClick()

        rule.onNodeWithText("No collections yet").assertIsDisplayed()
        rule.onNode(hasText("Collections") and isHeading()).assertIsSelected()
        rule.onNodeWithText("Expenses").performClick()
        assertEquals(listOf("expenses"), tapped)
    }

    /**
     * With the largest text the rows, the period and the tabs are still there.
     *
     * @throws AssertionError if one is missing.
     */
    @Test
    fun col5_ux1_theLargestTextKeepsEverythingThere() {
        collections.put("Made-up both", expenseIds = arrayOf("old", "new"))
        show(fontScale = 2f)

        rule.onNodeWithText("Made-up both").assertIsDisplayed()
        rule.onNodeWithText("All time").assertIsDisplayed()
        rule.onNodeWithText("Collections").assertIsDisplayed()
        rule.onAllNodesWithContentDescription("Search collections").assertCountEquals(1)
    }
}
