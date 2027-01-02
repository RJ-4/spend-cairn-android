package io.github.rj_4.spendcairn.ui

import android.content.res.Resources
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.rules.TestRule
import org.junit.runners.model.Statement

/** How long the screen may take to get a new density. */
private const val DENSITY_WAIT_MILLIS = 10_000L

/**
 * A rule that gives the whole screen a width in dp, for a dialog or a panel from the bottom. Each
 * is a window of its own, which a narrow box cannot make narrower. The density is changed before
 * the test, and so before an activity of an inner rule starts, and put back after it.
 *
 * Throws no exceptions. The rule throws what the test throws, and an AssertionError if the density
 * does not change.
 *
 * @param dp the width of the screen.
 * @return the rule, to put outside the Compose rule.
 */
internal fun screenWidth(dp: Int): TestRule = TestRule { test, _ ->
    /** The test between the two changes of the screen. */
    object : Statement() {
        /**
         * Runs the test on the screen of the new width.
         *
         * @throws Throwable what the test throws.
         */
        override fun evaluate() {
            val before = Regex("Override density: (\\d+)").find(shell("wm density"))
            val earlier = seenDensity()
            val density = Resources.getSystem().displayMetrics.widthPixels * 160 / dp
            try {
                shell("wm density $density")
                assertTrue("The density did not change", awaitDensity(density))
                test.evaluate()
            } finally {
                shell("wm density ${before?.groupValues?.get(1) ?: "reset"}")
                // The next test must not start on this screen. No assertion here, which would
                // hide why the test failed.
                awaitDensity(earlier)
            }
        }
    }
}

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
