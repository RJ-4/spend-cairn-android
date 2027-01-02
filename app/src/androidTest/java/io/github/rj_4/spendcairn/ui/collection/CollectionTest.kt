package io.github.rj_4.spendcairn.ui.collection

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.data.madeUpExpense
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Tests the screens of one collection, as a user sees them, with stored made-up data. */
class CollectionTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()
    private val storedExpenses = StoredExpenses(expenses)
    private val collections = FakeCollectionRepository(expenses)
    private val stored = StoredCollections(collections, storedExpenses)
    private val events = mutableListOf<String>()

    /**
     * Shows the screens of a collection.
     *
     * Throws no exceptions.
     *
     * @param id ID of the collection, or `null` for a new one.
     * @param fontScale text size setting of the phone. 2 is the largest.
     */
    private fun show(id: String?, fontScale: Float = 1f) {
        val drafts = SavedStateHandle()
        rule.setContent {
            WithoutKeyboard {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                    TaxiTheme {
                        Box(Modifier.size(360.dp, 740.dp)) {
                            // As the host does, a closed collection leaves the screen.
                            var open by remember { mutableStateOf(true) }
                            if (open) CollectionRoute(
                                id = id,
                                expenses = expenses,
                                collections = collections,
                                drafts = drafts,
                                onOpen = { events += "open $it" },
                                onClose = {
                                    events += "close"
                                    open = false
                                },
                                today = { LocalDate.of(2026, 12, 23) },
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Stores a trip with one expense, which is also in a wedding.
     *
     * Throws no exceptions.
     *
     * @return the trip's ID.
     */
    private fun trip(): String {
        storedExpenses.put(madeUpExpense("lunch"))
        val trip = stored.put("Made-up trip", expenseIds = arrayOf("lunch")).id
        stored.put("Made-up wedding", expenseIds = arrayOf("lunch"))
        return trip
    }

    /**
     * Scrolls the screen until a text is shown.
     *
     * @param text a part of the text.
     * @throws AssertionError if there is none.
     */
    private fun scrollTo(text: String) {
        rule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText(text, substring = true))
    }

    /** The screen shows the totals, the expense and the other collection it is in. */
    @Test
    fun col10ShowsTheCollection() {
        show(trip())

        rule.onNodeWithText("Made-up trip").assertIsDisplayed()
        scrollTo("Also in Made-up wedding")
        rule.onNodeWithText("1 expense").assertExists()
        rule.onNodeWithText("Made-up lunch").performClick()

        assertEquals(listOf("open lunch"), events)
    }

    /** With the largest text the row and the other collection are still there. */
    @Test
    fun col10WorksWithLargeText() {
        show(trip(), fontScale = 2f)

        scrollTo("Also in Made-up wedding")

        rule.onNodeWithText("Also in Made-up wedding").assertExists()
    }

    /** A used name is said and stops the button, and another name creates the collection. */
    @Test
    fun col1CreatesACollection() {
        stored.put("Made-up trip")
        show(null)

        rule.onNode(hasSetTextAction()).performTextInput("made-up trip")
        rule.onNodeWithText("Start adding expenses").performClick()

        rule.onNodeWithText("You already have a collection called “made-up trip”.")
            .assertIsDisplayed()
        rule.onNodeWithText("Start adding expenses").assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextReplacement("Made-up fair")
        rule.onNodeWithText("Start adding expenses").performClick()
        rule.onNodeWithText("Add to Made-up fair").assertIsDisplayed()
        rule.onNodeWithText("Done").performClick()
        rule.onNodeWithContentDescription("Edit collection").assertIsDisplayed()
        assertEquals(setOf("Made-up trip", "Made-up fair"), stored.names.values.toSet())
    }

    /** The pencil renames the collection. */
    @Test
    fun col3Renames() {
        show(trip())

        rule.onNodeWithContentDescription("Edit collection").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("Made-up journey")
        rule.onNodeWithText("Save changes").performClick()

        rule.onNodeWithText("Made-up journey").assertIsDisplayed()
    }

    /** The bin asks first, and deleting closes the collection and keeps the expense. */
    @Test
    fun col3Deletes() {
        val id = trip()
        show(id)

        rule.onNodeWithContentDescription("Edit collection").performClick()
        rule.onNodeWithContentDescription("Delete collection").performClick()
        rule.onNodeWithText("Made-up trip is removed. Its 1 expense stays in your expense list.")
            .assertIsDisplayed()
        rule.onNodeWithText("Delete").performClick()
        rule.waitForIdle()

        assertEquals(listOf("close"), events)
        assertEquals(null, stored.names[id])
        assertEquals(setOf("lunch"), storedExpenses.stored.keys)
    }

    /** "Add more" opens the list with ticks, and each tap is saved and counted. */
    @Test
    fun col11TicksExpenses() {
        val id = trip()
        storedExpenses.put(madeUpExpense("taxi").copy(description = "Made-up taxi"))
        show(id)

        rule.onNodeWithText("Add more").performClick()
        rule.onNode(hasText("Made-up lunch", substring = true) and isToggleable()).assertIsOn()
        rule.onNode(hasText("Made-up taxi", substring = true) and isToggleable())
            .assertIsOff()
            .performClick()
            .assertIsOn()

        rule.onNodeWithText("Made-up trip, 2 expenses", substring = true).assertIsDisplayed()
        assertEquals(setOf("lunch", "taxi"), stored.members(id).map { it.id }.toSet())
        rule.onNodeWithText("Done").performClick()
        scrollTo("2 expenses")
    }

    /** With the largest text the ticks and "Done" are still there. */
    @Test
    fun col11WorksWithLargeText() {
        val id = trip()
        show(id, fontScale = 2f)
        scrollTo("Add more")
        rule.onNodeWithText("Add more").performClick()

        scrollTo("Made-up lunch")

        rule.onNode(hasText("Made-up lunch", substring = true) and isToggleable()).assertIsOn()
        rule.onNodeWithText("Done").assertIsDisplayed()
    }

    /** An empty collection says so and offers to add expenses. */
    @Test
    fun col2ShowsAnEmptyCollection() {
        show(stored.put("Made-up fair").id)

        rule.onNodeWithText("No expenses yet").assertIsDisplayed()
        rule.onNodeWithText("Add expenses").performClick()

        rule.onNodeWithText("Add to Made-up fair").assertIsDisplayed()
    }

    /** The count and total of the server show although the name did not arrive. */
    @Test
    fun col11ShowsTheCountWithoutTheName() {
        val id = trip()
        storedExpenses.put(madeUpExpense("taxi").copy(description = "Made-up taxi"))
        show(id)
        rule.waitForIdle()
        collections.onGet = { ApiResult.Failure(ApiFailure.NoConnection) }

        rule.onNodeWithText("Add more").performClick()
        rule.onNode(hasText("Made-up taxi", substring = true) and isToggleable()).performClick()

        rule.onNodeWithText("2 expenses", substring = true).assertIsDisplayed()
    }

    /** The field loses the focus before the delete question, so no keyboard comes back after it. */
    @Test
    fun col3ClearsTheFocusBeforeTheDeleteQuestion() {
        show(trip())
        rule.onNodeWithContentDescription("Edit collection").performClick()
        rule.onNode(hasSetTextAction()).performClick().assertIsFocused()

        rule.onNodeWithContentDescription("Delete collection").performClick()

        rule.onNode(hasSetTextAction()).assertIsNotFocused()
    }
}
