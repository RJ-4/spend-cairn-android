package io.github.rj_4.spendcairn.ui.status

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.ui.theme.DarkTaxiColors
import io.github.rj_4.spendcairn.ui.theme.LightTaxiColors
import io.github.rj_4.spendcairn.ui.theme.TaxiColors
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Tests what the server status screen shows. */
class ServerStatusScreenTest {
    /** Draws composables on the device. */
    @get:Rule
    val rule = createComposeRule()

    private var checksAsked = 0

    /**
     * Shows the screen in the theme.
     *
     * Throws no exceptions.
     *
     * @param status what the screen shows.
     * @param dark whether to use dark mode.
     * @param fontScale text size setting of the phone. 2 is the largest.
     */
    private fun show(status: ServerStatus, dark: Boolean = false, fontScale: Float = 1f) {
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                TaxiTheme(dark = dark) {
                    // A small phone.
                    Box(Modifier.size(360.dp, 640.dp)) {
                        ServerStatusScreen(status = status, onCheckAgain = { checksAsked++ })
                    }
                }
            }
        }
    }

    /**
     * Checks that unreachable says so and offers to check again.
     *
     * @throws AssertionError if the words are missing or the button does nothing.
     */
    @Test
    fun app3_unreachableSaysSoAndOffersToCheckAgain() {
        show(ServerStatus.Unreachable)

        rule.onNodeWithText("Server not reachable").assertIsDisplayed()
        rule.onNodeWithText("needs the server", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Check again").assertHasClickAction().performClick()

        assertEquals(1, checksAsked)
    }

    /**
     * Checks that reachable is said in words.
     *
     * @throws AssertionError if the words are missing.
     */
    @Test
    fun ux2_reachableIsSaidInWords() {
        show(ServerStatus.Reachable)

        rule.onNodeWithText("Server reachable").assertIsDisplayed()
        rule.onNodeWithText("SpendCairn can reach the server.").assertIsDisplayed()
    }

    /**
     * Checks that checking is said in words.
     *
     * @throws AssertionError if the words are missing.
     */
    @Test
    fun ux2_checkingIsSaidInWords() {
        show(ServerStatus.Checking)

        rule.onNodeWithText("Checking the server").assertIsDisplayed()
    }

    /**
     * Checks that answer is a heading that TalkBack announces.
     *
     * @throws AssertionError if TalkBack would not announce the answer as a heading.
     */
    @Test
    fun ux2_answerIsAHeadingThatTalkBackAnnounces() {
        show(ServerStatus.Unreachable)

        rule.onNodeWithText("Server not reachable")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    /**
     * Checks that everything can be reached with the largest text.
     *
     * @throws AssertionError if something cannot be reached with the largest text.
     */
    @Test
    fun ux2_everythingCanBeReachedWithTheLargestText() {
        show(ServerStatus.Unreachable, fontScale = 2f)

        rule.onNodeWithText("Server not reachable").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("needs the server", substring = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Check again").assertIsDisplayed().assertHeightIsAtLeast(50.dp)
    }

    /**
     * Checks that light mode uses the light colours.
     *
     * @throws AssertionError if the page does not have the light page colour.
     */
    @Test
    fun ux1_lightModeUsesTheLightColours() = assertPageColour(dark = false, LightTaxiColors)

    /**
     * Checks that dark mode uses the dark colours.
     *
     * @throws AssertionError if the page does not have the dark page colour.
     */
    @Test
    fun ux1_darkModeUsesTheDarkColours() = assertPageColour(dark = true, DarkTaxiColors)

    /**
     * Draws the screen and looks at a corner of the page.
     *
     * @param dark whether to use dark mode.
     * @param colors colours that the page must have.
     * @throws AssertionError if the colour differs.
     */
    private fun assertPageColour(dark: Boolean, colors: TaxiColors) {
        show(ServerStatus.Reachable, dark = dark)

        val pixel = rule.onRoot().captureToImage().toPixelMap()[2, 2]

        assertEquals(colors.bg, pixel)
    }
}
