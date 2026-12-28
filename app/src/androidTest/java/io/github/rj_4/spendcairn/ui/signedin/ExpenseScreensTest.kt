package io.github.rj_4.spendcairn.ui.signedin

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Stands for the ViewModel of a screen, and records that it was made and cleared. */
private class Screen(private val log: MutableList<String>, private val name: String) : ViewModel() {
    init {
        log += "made $name"
    }

    /** Records that the ViewModel is gone. Throws no exceptions. */
    override fun onCleared() {
        log += "cleared $name"
    }
}

/** Tests how the list and the expense form take turns, with stand-ins for both. */
class ExpenseScreensTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val log = mutableListOf<String>()

    private val screens: @Composable () -> Unit = {
        TaxiTheme {
            ExpenseScreens(
                list = { onAdd, onOpen ->
                    viewModel { Screen(log, "list") }
                    var taps by rememberSaveable { mutableIntStateOf(0) }
                    Column {
                        TextButton({ taps++ }) { Text("Tapped $taps") }
                        TextButton(onAdd) { Text("Add") }
                        TextButton({ onOpen("made-up-id") }) { Text("Open") }
                    }
                },
                form = { id, onClose ->
                    viewModel { Screen(log, "form ${id ?: "new"}") }
                    TextButton(onClose) { Text("Close the form for ${id ?: "a new one"}") }
                },
            )
        }
    }

    /** Shows the two stand-ins. Throws no exceptions. */
    private fun show() = rule.setContent(screens)

    /**
     * Taps a button.
     *
     * @param text the whole text of the button.
     * @throws AssertionError if there is no such button.
     */
    private fun tap(text: String) = rule.onNodeWithText(text).performClick()

    /**
     * The form opens for a new expense or for one to edit, and every opening starts afresh, while
     * the list keeps what it had.
     *
     * @throws AssertionError if a screen is wrong, or a ViewModel is kept or cleared wrongly.
     */
    @Test
    fun exp6_theFormStartsAfreshEachTimeAndTheListIsKept() {
        show()
        tap("Tapped 0")

        tap("Add")
        tap("Close the form for a new one")
        tap("Open")
        tap("Close the form for made-up-id")
        tap("Add")
        tap("Close the form for a new one")

        rule.onNodeWithText("Tapped 1").assertIsDisplayed()
        rule.runOnIdle {
            assertEquals(
                listOf(
                    "made list",
                    "made form new",
                    "cleared form new",
                    "made form made-up-id",
                    "cleared form made-up-id",
                    "made form new",
                    "cleared form new",
                ),
                log,
            )
        }
    }

    /**
     * The back button closes the form.
     *
     * @throws AssertionError if the list does not come back.
     */
    @Test
    fun exp6_theBackButtonClosesTheForm() {
        show()
        tap("Open")
        rule.onNodeWithText("Close the form for made-up-id").assertIsDisplayed()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.onNodeWithText("Add").assertIsDisplayed()
    }

    /**
     * The open form stays open, with its ViewModel, when the phone is turned.
     *
     * @throws AssertionError if the list comes back or the form starts again.
     */
    @Test
    fun app3_theOpenFormStaysWhenTheScreenIsMadeAgain() {
        show()
        tap("Open")
        rule.waitForIdle()

        rule.activityRule.scenario.recreate()
        rule.activityRule.scenario.onActivity { it.setContent(content = screens) }

        rule.onNodeWithText("Close the form for made-up-id").assertIsDisplayed()
        rule.runOnIdle { assertEquals(listOf("made list", "made form made-up-id"), log) }
    }
}
