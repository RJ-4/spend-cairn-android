package io.github.rj_4.spendcairn.ui.session

import android.text.Spanned
import android.text.style.ClickableSpan
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.ui.theme.DarkTaxiColors
import io.github.rj_4.spendcairn.ui.theme.LightTaxiColors
import io.github.rj_4.spendcairn.ui.theme.TaxiColors
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A made-up privacy notice. */
private val NOTICE = Notice(2, "Privacy notice", listOf("This is a made-up first paragraph.", "And a second one."))

/** The line under the Google button when the notice is loaded. */
private const val CONSENT =
    "By continuing, you confirm you are 18 or older and accept the privacy notice."

/** The text of the button that accepts the notice. */
private const val ACCEPT = "I am 18 or older, and I accept"

/** Tests what each state of the session shows, and what its buttons do. */
class SessionScreenTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf<SessionState>(SessionState.Loading)
    private val tapped = mutableListOf<String>()

    /**
     * Shows the screen of a state in the theme, on a small phone.
     *
     * Throws no exceptions.
     *
     * @param first the state.
     * @param dark whether to use dark mode.
     * @param fontScale text size setting of the phone. 2 is the largest.
     */
    private fun show(first: SessionState, dark: Boolean = false, fontScale: Float = 1f) {
        state = first
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                TaxiTheme(dark = dark) {
                    Box(Modifier.size(360.dp, 640.dp)) {
                        SessionScreen(
                            state = state,
                            installedVersion = "1.0.0",
                            onContinueWithGoogle = { tapped += "google" },
                            onAcceptNotice = { tapped += "accept" },
                            onRetry = { tapped += "retry" },
                            onLogOut = { tapped += "logOut" },
                            onUseAnotherAccount = { tapped += "anotherAccount" },
                        )
                    }
                }
            }
        }
    }

    /**
     * Finds a text.
     *
     * Throws no exceptions.
     *
     * @param text the whole text.
     * @return the node that has it.
     */
    private fun text(text: String): SemanticsNodeInteraction = rule.onNodeWithText(text)

    /**
     * Checks that a text is a heading.
     *
     * @param text the whole text.
     * @throws AssertionError if TalkBack would not announce it as a heading.
     */
    private fun assertHeading(text: String) {
        text(text).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    /**
     * Checks that waiting is said in words and offers nothing to tap.
     *
     * @throws AssertionError if the word is missing.
     */
    @Test
    fun ux2_loadingIsSaidInWords() {
        show(SessionState.Loading)

        text("Loading").assertIsDisplayed()
        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
    }

    /**
     * Checks that the button of the login screen starts the Google login.
     *
     * @throws AssertionError if the screen lacks its words or the button does nothing.
     */
    @Test
    fun auth1_continueWithGoogleStartsTheLogin() {
        show(SessionState.LoggedOut(NOTICE))

        assertHeading("SpendCairn")
        text("Know what you really spent, apart from what you paid for others.").assertIsDisplayed()
        text("Continue with Google").assertIsEnabled().performClick()

        assertEquals(listOf("google"), tapped)
    }

    /**
     * Checks that the login screen says what tapping the button confirms.
     *
     * @throws AssertionError if the age or the notice is not named.
     */
    @Test
    fun auth5_loginSaysThatContinuingConfirmsTheAgeAndAcceptsTheNotice() {
        show(SessionState.LoggedOut(NOTICE))

        text(CONSENT).assertIsDisplayed()
    }

    /**
     * Checks that the link shows the server's notice without logging in, and that Back returns.
     *
     * @throws AssertionError if the notice is not shown or not left.
     */
    @Test
    fun auth5_theLinkShowsTheNoticeAndBackReturns() {
        show(SessionState.LoggedOut(NOTICE))

        text(CONSENT).performFirstLinkClick()

        assertHeading("Privacy notice")
        text("This is a made-up first paragraph.").assertIsDisplayed()
        text("And a second one.").assertIsDisplayed()
        // Reading it accepts nothing.
        text(ACCEPT).assertDoesNotExist()
        text("Back").performClick()

        text("Continue with Google").assertIsDisplayed()
        assertEquals(emptyList<String>(), tapped)
    }

    /**
     * Checks that the phone's back button returns from the notice.
     *
     * @throws AssertionError if the login screen is not shown again.
     */
    @Test
    fun auth5_thePhonesBackButtonReturnsFromTheNotice() {
        show(SessionState.LoggedOut(NOTICE))
        text(CONSENT).performFirstLinkClick()
        text("Back").assertIsDisplayed()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        text("Continue with Google").assertIsDisplayed()
    }

    /**
     * Asks Android what TalkBack gets for the line, and checks that it holds a link.
     *
     * @throws AssertionError if "privacy notice" is not marked as a link.
     */
    @Test
    fun ux2_theNoticeLinkIsAnnouncedAsALink() {
        show(SessionState.LoggedOut(NOTICE))
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

        /**
         * Looks for the line in a node and below it.
         *
         * Throws no exceptions.
         *
         * @param node where to look.
         * @return the text of the line, or `null`.
         */
        fun find(node: AccessibilityNodeInfo?): CharSequence? = when {
            node == null -> null
            node.text?.toString() == CONSENT -> node.text
            else -> (0 until node.childCount).firstNotNullOfOrNull { find(node.getChild(it)) }
        }

        var line: CharSequence? = null
        rule.waitUntil("the line reaches accessibility services", 5_000) {
            line = find(automation.rootInActiveWindow)
            line != null
        }
        val spanned = line as Spanned
        val links = spanned.getSpans(0, spanned.length, ClickableSpan::class.java)
        assertTrue(links.map { spanned.substring(spanned.getSpanStart(it), spanned.getSpanEnd(it)) }
            .contains("privacy notice"))
    }

    /**
     * Checks that without a notice there is no link, and the line does not say that the tap accepts.
     *
     * @throws AssertionError if the line differs or the button is missing.
     */
    @Test
    fun auth5_withoutTheNoticeTheLineSaysThatAcceptingComesLater() {
        show(SessionState.LoggedOut(notice = null))

        text(CONSENT).assertDoesNotExist()
        rule.onNodeWithText("You will be asked to accept it after you log in.", substring = true)
            .assertIsDisplayed()
        text("Continue with Google").assertIsEnabled()
    }

    /**
     * Checks that a running login is said in words and cannot be started twice.
     *
     * @throws AssertionError if the button does not wait.
     */
    @Test
    fun auth1_aRunningLoginIsSaidAndTheButtonWaits() {
        show(SessionState.LoggedOut(NOTICE, signingIn = true))

        text("Signing in").assertIsDisplayed().assertIsNotEnabled()
        text("Continue with Google").assertDoesNotExist()
    }

    /**
     * Checks that each problem of a login is said in words.
     *
     * @throws AssertionError if a message is missing or TalkBack would not read it.
     */
    @Test
    fun auth1_aLoginThatDidNotWorkIsSaidInWords() {
        show(SessionState.LoggedOut(NOTICE, problem = LoginProblem.Google))
        rule.onNodeWithText("Google sign-in did not work.", substring = true)
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))

        state = SessionState.LoggedOut(
            NOTICE,
            problem = LoginProblem.Server(ApiFailure.Other("LOGIN_FAILED")),
        )
        text("SpendCairn could not log you in. Try again.").assertIsDisplayed()

        state = SessionState.LoggedOut(NOTICE, problem = LoginProblem.Server(ApiFailure.RateLimited(30)))
        text("Too many tries. Wait a moment, then try again.").assertIsDisplayed()
        text("Continue with Google").assertIsEnabled()
    }

    /**
     * Checks that a refused account is told why, and can choose another one.
     *
     * @throws AssertionError if the words are missing or the button does nothing.
     */
    @Test
    fun auth3_notOpenOffersAnotherAccount() {
        show(SessionState.NotOpen)

        assertHeading("SpendCairn is not open yet")
        text("Only approved Google accounts can log in for now.").assertIsDisplayed()
        text("Use another account").performClick()

        assertEquals(listOf("anotherAccount"), tapped)
    }

    /**
     * Checks that the notice is accepted only by its button, which also confirms the age.
     *
     * @throws AssertionError if something is accepted without a tap, or the tap does nothing.
     */
    @Test
    fun auth5_theNoticeIsAcceptedOnlyByTheButtonThatConfirmsTheAge() {
        show(SessionState.NoticeRequired(NOTICE))

        assertHeading("Privacy notice")
        text("This is a made-up first paragraph.").assertIsDisplayed()
        rule.waitForIdle()
        assertEquals(emptyList<String>(), tapped)

        text(ACCEPT).performClick()

        assertEquals(listOf("accept"), tapped)
    }

    /**
     * Checks that a running acceptance is said in words and cannot be sent twice.
     *
     * @throws AssertionError if the button does not wait.
     */
    @Test
    fun auth5_whileTheAnswerIsSavedTheButtonWaits() {
        show(SessionState.NoticeRequired(NOTICE, accepting = true))

        text("Saving your answer").assertIsNotEnabled()
    }

    /**
     * Checks that a failed acceptance is said in words and can be tried again.
     *
     * @throws AssertionError if a message is missing.
     */
    @Test
    fun auth5_anAcceptanceThatFailedIsSaidInWords() {
        show(SessionState.NoticeRequired(NOTICE, problem = ApiFailure.Other(null)))
        text("Your answer could not be saved. Try again.").assertIsDisplayed()

        state = SessionState.NoticeRequired(NOTICE, problem = ApiFailure.RateLimited(null))
        text("Too many tries. Wait a moment, then try again.").assertIsDisplayed()
        text(ACCEPT).assertIsEnabled()
    }

    /**
     * Checks that the screen after login shows the name and can log out.
     *
     * @throws AssertionError if the name is missing or the button does nothing.
     */
    @Test
    fun auth6_afterLoginTheNameIsShownAndLogOutLogsOut() {
        show(SessionState.LoggedIn("Asha"))

        assertHeading("Hello, Asha")
        text("Log out").performClick()

        assertEquals(listOf("logOut"), tapped)
    }

    /**
     * Checks that an old version shows both versions and nothing to tap.
     *
     * @throws AssertionError if a version is missing or something can be tapped.
     */
    @Test
    fun app2_anOldVersionShowsBothVersionsAndNothingElseCanBeDone() {
        show(SessionState.UpdateRequired("1.2.0"))

        assertHeading("Install the new version")
        rule.onNodeWithText("Ask the person who shared SpendCairn", substring = true).assertIsDisplayed()
        text("Installed 1.0.0, needed 1.2.0").assertIsDisplayed()
        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
    }

    /**
     * Checks that an old version is shown also when the server did not say which one works.
     *
     * @throws AssertionError if the installed version is missing.
     */
    @Test
    fun app2_withoutTheNeededVersionTheInstalledOneIsShown() {
        show(SessionState.UpdateRequired(minimumVersion = null))

        text("Installed 1.0.0").assertIsDisplayed()
    }

    /**
     * Checks that no connection offers Retry.
     *
     * @throws AssertionError if the words are missing or the button does nothing.
     */
    @Test
    fun app3_noConnectionSaysSoAndOffersRetry() {
        show(SessionState.NoConnection)

        assertHeading("No connection")
        text("SpendCairn needs the internet to load your expenses.").assertIsDisplayed()
        text("Retry").performClick()

        assertEquals(listOf("retry"), tapped)
    }

    /**
     * Checks that a server error offers Retry.
     *
     * @throws AssertionError if the words are missing or the button does nothing.
     */
    @Test
    fun app3_aServerErrorSaysSoAndOffersRetry() {
        show(SessionState.Unavailable(ApiFailure.Other("INTERNAL_SERVER_ERROR")))

        assertHeading("Something went wrong")
        text("The server could not do this. Try again in a moment.").assertIsDisplayed()
        text("Retry").performClick()

        assertEquals(listOf("retry"), tapped)
    }

    /**
     * Checks that a rate limit says how long to wait.
     *
     * @throws AssertionError if the time or the Retry button is missing.
     */
    @Test
    fun app3_aRateLimitSaysHowLongToWaitAndOffersRetry() {
        show(SessionState.Unavailable(ApiFailure.RateLimited(30)))

        assertHeading("Too many tries")
        text("Wait 30 seconds, then try again.").assertIsDisplayed()
        text("Retry").assertHasClickAction()

        state = SessionState.Unavailable(ApiFailure.RateLimited(1))
        text("Wait 1 second, then try again.").assertIsDisplayed()

        state = SessionState.Unavailable(ApiFailure.RateLimited(null))
        text("Wait a moment, then try again.").assertIsDisplayed()
    }

    /**
     * Checks that everything on the login screen can be reached with the largest text.
     *
     * @throws AssertionError if something cannot be reached.
     */
    @Test
    fun ux2_theLoginScreenCanBeReachedWithTheLargestText() {
        show(SessionState.LoggedOut(NOTICE, problem = LoginProblem.Google), fontScale = 2f)

        text("SpendCairn").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Know what you really spent", substring = true)
            .performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Google sign-in did not work.", substring = true)
            .performScrollTo().assertIsDisplayed()
        text("Continue with Google").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(50.dp)
        text(CONSENT).performScrollTo().assertIsDisplayed()
    }

    /**
     * Checks that the screens with a button keep it in reach with the largest text.
     *
     * @throws AssertionError if the button or the text cannot be reached.
     */
    @Test
    fun ux2_theButtonStaysInReachWithTheLargestText() {
        show(SessionState.NotOpen, fontScale = 2f)

        text("Only approved Google accounts can log in for now.").performScrollTo().assertIsDisplayed()
        text("Use another account").assertIsDisplayed().assertHeightIsAtLeast(50.dp)

        state = SessionState.NoticeRequired(NOTICE, problem = ApiFailure.Other(null))
        text("And a second one.").performScrollTo().assertIsDisplayed()
        text(ACCEPT).assertIsDisplayed()

        state = SessionState.UpdateRequired("1.2.0")
        text("Installed 1.0.0, needed 1.2.0").performScrollTo().assertIsDisplayed()
    }

    /**
     * Checks that light mode uses the light page colour.
     *
     * @throws AssertionError if the colour differs.
     */
    @Test
    fun ux1_lightModeUsesTheLightColours() = assertPageColour(dark = false, LightTaxiColors)

    /**
     * Checks that dark mode uses the dark page colour.
     *
     * @throws AssertionError if the colour differs.
     */
    @Test
    fun ux1_darkModeUsesTheDarkColours() = assertPageColour(dark = true, DarkTaxiColors)

    /**
     * Draws the login screen and looks at its top corner.
     *
     * @param dark whether to use dark mode.
     * @param colors colours that the page must have.
     * @throws AssertionError if the colour differs.
     */
    private fun assertPageColour(dark: Boolean, colors: TaxiColors) {
        show(SessionState.LoggedOut(NOTICE), dark = dark)

        val pixel = rule.onRoot().captureToImage().toPixelMap()[2, 2]

        assertEquals(colors.bg, pixel)
    }
}
