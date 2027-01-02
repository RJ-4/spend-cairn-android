package io.github.rj_4.spendcairn.ui.expenseform

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakePaymentModeStore
import io.github.rj_4.spendcairn.data.StoredCollections
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The row that opens the collapsed part of a new expense. */
private const val MORE = "Amount paid, sharing, category and more"

/**
 * Tests "Collections" on the expense form (COL-12). The repositories are fakes that store as the
 * server does. No keyboard opens (see [WithoutKeyboard]).
 */
class FormCollectionsTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val expenses = FakeExpenseRepository()
    private val server = StoredExpenses(expenses)
    private val collections = FakeCollectionRepository(expenses)
    private val stored = StoredCollections(collections, server)

    /** Stores two collections and shows the form for a new expense. Throws no exceptions. */
    @Before
    fun openForm() {
        stored.put("Made-up trip")
        stored.put("Made-up wedding")
        val drafts = SavedStateHandle()
        val modes = FakePaymentModeStore()
        rule.setContent {
            WithoutKeyboard {
                TaxiTheme {
                    AddExpenseRoute(expenses, collections, drafts, modes, onClose = {})
                }
            }
        }
    }

    /**
     * Opens the details and the panel of collections.
     *
     * @throws AssertionError if a row is missing.
     */
    private fun openPanel() {
        rule.onNodeWithText(MORE).performScrollTo().performClick()
        rule.onNodeWithText("Collections").performScrollTo().performClick()
        rule.onNodeWithText("Which collections?").assertIsDisplayed()
    }

    /**
     * A line of the panel with its tick box.
     *
     * Throws no exceptions.
     *
     * @param name name of the collection.
     * @return the node.
     */
    private fun line(name: String) = rule.onNode(hasText(name) and isToggleable())

    /**
     * Collections are part of the collapsed details only.
     *
     * @throws AssertionError if the row shows before the details are opened.
     */
    @Test
    fun col12_collectionsAreInTheCollapsedDetails() {
        rule.onNodeWithText("Collections").assertDoesNotExist()

        rule.onNodeWithText(MORE).performScrollTo().performClick()

        rule.onNodeWithText("None").performScrollTo().assertIsDisplayed()
    }

    /**
     * The ticked collections show as the first name and how many more, and are saved with the
     * expense.
     *
     * @throws AssertionError if the row or what is stored differs.
     */
    @Test
    fun col12_tickedCollectionsAreShownAndSaved() {
        rule.onNodeWithText("Bill amount").performTextInput("180")
        rule.onNodeWithText("Description").performTextInput("Made-up auto ride")
        openPanel()

        line("Made-up wedding").assertIsOff().performClick().assertIsOn()
        line("Made-up trip").performClick().assertIsOn()
        rule.onNodeWithText("Done").performClick()

        rule.onNodeWithText("Which collections?").assertDoesNotExist()
        rule.onNodeWithText("Made-up trip").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("and 1 more", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Save expense").performClick()
        rule.waitForIdle()
        assertEquals(
            listOf("Made-up trip", "Made-up wedding"),
            server.stored.values.single().collections.map { it.name },
        )
    }

    /**
     * A new collection is created from the panel and ticked.
     *
     * @throws AssertionError if it is not there or not ticked.
     */
    @Test
    fun col12_aNewCollectionIsCreatedAndTicked() {
        openPanel()
        rule.onNodeWithText("New collection").performScrollTo().performClick()
        rule.onNodeWithText("Name").performTextInput("Made-up move")

        rule.onNodeWithText("Create").performScrollTo().performClick()

        line("Made-up move").performScrollTo().assertIsOn()
        assertEquals(3, stored.names.size)
    }

    /**
     * A name that another collection has is refused with words.
     *
     * @throws AssertionError if nothing is said.
     */
    @Test
    fun col1_aNameAlreadyUsedIsSaid() {
        openPanel()
        rule.onNodeWithText("New collection").performScrollTo().performClick()
        rule.onNodeWithText("Name").performTextInput("made-up trip")

        rule.onNodeWithText("Create").performScrollTo().performClick()

        rule.onNodeWithText("You already have a collection called “made-up trip”.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    /**
     * "Save" is off while a new collection is being created.
     *
     * @throws AssertionError if it can be tapped.
     */
    @Test
    fun col12_saveIsOffWhileACollectionIsCreated() {
        val held = CompletableDeferred<Unit>()
        val creates = collections.onCreate
        collections.onCreate = { id, name ->
            held.await()
            creates(id, name)
        }
        openPanel()
        rule.onNodeWithText("New collection").performScrollTo().performClick()
        rule.onNodeWithText("Name").performTextInput("Made-up move")
        rule.onNodeWithText("Create").performScrollTo().performClick()

        rule.onNodeWithText("Save expense").assertIsNotEnabled()
        held.complete(Unit)

        rule.onNodeWithText("Save expense").assertIsEnabled()
    }
}
