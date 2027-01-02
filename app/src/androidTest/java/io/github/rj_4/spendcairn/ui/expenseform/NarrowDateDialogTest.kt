package io.github.rj_4.spendcairn.ui.expenseform

import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakePaymentModeStore
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.screenWidth
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The width in dp of a phone with the largest display size. */
private const val NARROW = 320

/**
 * The moment the form takes for now, late in a month. Before the first Saturday of a month every
 * Saturday would be in the future, and so not to be chosen.
 */
private val NOW = Clock.fixed(Instant.parse("2026-12-28T06:00:00Z"), ZoneOffset.UTC)

/**
 * Tests the form's date dialog on a narrow phone. A dialog is a window of its own, which a narrow
 * box cannot make narrower, so the whole screen gets the density of the largest display size.
 */
class NarrowDateDialogTest {
    /** Draws composables in an empty activity. */
    private val compose = createAndroidComposeRule<ComponentActivity>()

    /** The screen first, then the activity. */
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(screenWidth(NARROW)).around(compose)

    /**
     * The dialog shows all its days, and a tap reaches one (UX-1).
     *
     * @throws AssertionError if a Saturday, the last day of a row, or "OK" reaches past the screen.
     */
    @Test
    fun ux1_theFormsDateDialogFitsANarrowPhone() {
        compose.setContent {
            WithoutKeyboard {
                TaxiTheme {
                    AddExpenseRoute(
                        FakeExpenseRepository(),
                        FakeCollectionRepository(),
                        SavedStateHandle(),
                        FakePaymentModeStore(),
                        onClose = {},
                        clock = NOW,
                    )
                }
            }
        }
        compose.onNodeWithText("Other date").performScrollTo().performClick()

        // The dialog is wider than the window without the shrinking, and reaches past both sides.
        val saturdays =
            compose.onAllNodes(hasText("Saturday", substring = true) and hasClickAction())
        val days = saturdays.fetchSemanticsNodes()
        assertTrue("No Saturdays found", days.isNotEmpty())
        val width = Resources.getSystem().displayMetrics.widthPixels
        (days + compose.onNodeWithText("OK").fetchSemanticsNode()).forEach {
            val bounds = it.boundsInRoot
            assertTrue("$bounds of $width", bounds.left >= 0 && bounds.right <= width)
        }
        saturdays[0].performClick().assertIsSelected()
    }
}
