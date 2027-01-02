package io.github.rj_4.spendcairn.ui.expenseform

import android.content.res.Resources
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakePaymentModeStore
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The width in dp of a phone with the largest display size. */
private const val NARROW = 320

/** How long the screen may take to get a new density. */
private const val DENSITY_WAIT_MILLIS = 10_000L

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

    /** Makes the screen narrow before the activity starts, and puts it back after the test. */
    private val narrowScreen = TestRule { test, _ ->
        /** The test between the two changes of the screen. */
        object : Statement() {
            /**
             * Runs the test on the narrow screen.
             *
             * @throws Throwable what the test throws.
             */
            override fun evaluate() {
                val before = Regex("Override density: (\\d+)").find(shell("wm density"))
                val earlier = seenDensity()
                val density = Resources.getSystem().displayMetrics.widthPixels * 160 / NARROW
                try {
                    shell("wm density $density")
                    assertTrue("The density did not change", awaitDensity(density))
                    test.evaluate()
                } finally {
                    shell("wm density ${before?.groupValues?.get(1) ?: "reset"}")
                    // The next test must not start on the narrow screen. No assertion here,
                    // which would hide why the test failed.
                    awaitDensity(earlier)
                }
            }
        }
    }

    /** The screen first, then the activity. */
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(narrowScreen).around(compose)

    /**
     * Runs a shell command on the device and waits until it has ended.
     *
     * Throws no exceptions of its own.
     *
     * @param command the command and its arguments.
     * @return what it printed.
     */
    private fun shell(command: String): String {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).use {
            it.readBytes().decodeToString()
        }
    }

    /**
     * Reads the density that the app sees now.
     *
     * Throws no exceptions.
     *
     * @return the density in dots per inch.
     */
    private fun seenDensity(): Int = InstrumentationRegistry.getInstrumentation()
        .targetContext.resources.configuration.densityDpi

    /**
     * Waits until the app sees a density, for [DENSITY_WAIT_MILLIS] at most.
     *
     * Throws no exceptions.
     *
     * @param density the density in dots per inch.
     * @return whether it came.
     */
    private fun awaitDensity(density: Int): Boolean {
        val end = System.currentTimeMillis() + DENSITY_WAIT_MILLIS
        while (seenDensity() != density) {
            if (System.currentTimeMillis() >= end) return false
            Thread.sleep(50)
        }
        return true
    }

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
