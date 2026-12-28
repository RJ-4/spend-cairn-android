package io.github.rj_4.spendcairn.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.InterceptPlatformTextInput
import kotlinx.coroutines.awaitCancellation

/**
 * Keeps the keyboard away from what a test shows. Fields still take the cursor and text.
 *
 * The keyboard moves what stands above it, such as "Save", in its own time, which Compose's tests
 * do not wait for. A tap is aimed at where a button is before the tap is sent, so a button that
 * moves in between is missed. A test puts text straight into a field and taps at once, sooner than
 * a user can, so the keyboard adds nothing to what these tests check.
 *
 * Throws no exceptions.
 *
 * @param content what the test shows.
 */
@Composable
fun WithoutKeyboard(content: @Composable () -> Unit) {
    // The keyboard is never asked to open: each request waits until the field gives it up.
    InterceptPlatformTextInput({ _, _ -> awaitCancellation() }, content)
}
