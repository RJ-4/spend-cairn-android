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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakeProfileRepository
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.ui.listTitle
import io.github.rj_4.spendcairn.ui.noDeletion
import io.github.rj_4.spendcairn.ui.openExpenses
import io.github.rj_4.spendcairn.ui.signedin.SignedInScreen
import io.github.rj_4.spendcairn.ui.tab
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

/** The text of the button that does not accept it. */
private const val DECLINE = "Do not accept and log out"

/** A made-up notice that is longer than a screen. */
private val LONG_NOTICE = Notice(
    3,
    "Privacy notice",
    List(12) { "Made-up paragraph ${it + 1}. It says nothing real, and it is here to fill the screen." },
)

/** Tests what each state of the session shows, and what its buttons do. */
class SessionScreenTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf<SessionState>(SessionState.Loading)
    private val tapped = mutableListOf<String>()
    private val expenses = FakeExpenseRepository()
    private val drafts = SavedStateHandle()

    /**
     * Shows the screen of a state in the theme, on a small phone.
     *
     * Throws no exceptions.
     *
     * @param first the state.
     * @param dark whether to use dark mode.
     * @param fontScale text size setting of the phone. 2 is the largest.
     * @param height height of the screen. A phone on its side has little.
     */
    private fun show(
        first: SessionState,
        dark: Boolean = false,
        fontScale: Float = 1f,
        height: Dp = 640.dp,
    ) {
        state = first
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                TaxiTheme(dark = dark) {
                    Box(Modifier.size(360.dp, height)) {
                        SessionScreen(
                            state = state,
                            installedVersion = "1.0.0",
                            onContinueWithGoogle = { tapped += "google" },
                            onAcceptNotice = { tapped += "accept" },
                            onRetry = { tapped += "retry" },
                            onLogOut = { tapped += "logOut" },
                            onUseAnotherAccount = { tapped += "anotherAccount" },
                            signedIn = { name, modifier ->
                                SignedInScreen(
                                    name,
                                    expenses,
                                    FakeProfileRepository(),
                                    FakeCollectionRepository(expenses),
                                    drafts,
                                    "1.0.0",
                                    { tapped += "logOut" },
                                    noDeletion(),
                                    modifier,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    /** Matches what TalkBack announces as a button. */
    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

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
        text(DECLINE).assertDoesNotExist()
        text("Back").assert(isButton).performClick()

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
     * Checks that the notice can be refused, which logs out, and that TalkBack gets two buttons.
     *
     * @throws AssertionError if the button is missing or does something else.
     */
    @Test
    fun auth5_theNoticeCanBeRefusedByLoggingOut() {
        show(SessionState.NoticeRequired(NOTICE))

        text(ACCEPT).assert(isButton)
        text(DECLINE).assert(isButton).assertHeightIsAtLeast(50.dp).performClick()

        assertEquals(listOf("logOut"), tapped)
    }

    /**
     * Checks that a newer text, which has more paragraphs, says that it changed, starts at the top
     * and is accepted only by another tap.
     *
     * @throws AssertionError if the change is not said, or something is tapped by itself.
     */
    @Test
    fun priv2_aChangedNoticeSaysSoAndStartsAtTheTop() {
        val old = LONG_NOTICE.copy(version = 2, paragraphs = LONG_NOTICE.paragraphs.dropLast(1))
        show(SessionState.NoticeRequired(old))
        rule.onNodeWithText("Made-up paragraph 11.", substring = true).performScrollTo()
        text("Privacy notice").assertIsNotDisplayed()

        // The same steps as in the app: the answer is sent, then the newer text arrives.
        state = SessionState.NoticeRequired(old, accepting = true)
        text("Saving your answer").assertIsNotEnabled()
        state = SessionState.NoticeRequired(LONG_NOTICE, problem = ApiFailure.NoticeOutdated)

        text("The notice has changed. Read the new text before you accept it.")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        text("Privacy notice").assertIsDisplayed()
        text(ACCEPT).assertIsEnabled()
        assertEquals(emptyList<String>(), tapped)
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
        text(DECLINE).assertIsNotEnabled()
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
     * Checks that Home comes first after login, and that the avatar opens Profile there and on
     * the expense list, where "Log out" is.
     *
     * @throws AssertionError if Home or the list is missing or "Log out" does nothing.
     */
    @Test
    fun home1_auth6_afterLoginHomeIsShownAndBothAvatarsLeadToLogOut() {
        show(SessionState.LoggedIn("Asha"))

        rule.onNode(tab("Home")).assertIsSelected()
        rule.onNodeWithContentDescription("Profile").performClick()
        text("Log out").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.openExpenses()
        rule.onNode(listTitle).assertIsDisplayed()
        rule.onNodeWithContentDescription("Profile").performClick()
        text("Log out").performClick()

        assertEquals(listOf("logOut", "logOut"), tapped)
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
     * Checks that a long notice can be read to its end with the largest text, in dark mode, with
     * both buttons in reach.
     *
     * @throws AssertionError if text or a button cannot be reached.
     */
    @Test
    fun priv1_aLongNoticeCanBeReadWithTheLargestText() {
        show(SessionState.NoticeRequired(LONG_NOTICE), dark = true, fontScale = 2f)

        assertHeading("Privacy notice")
        text("Privacy notice").assertIsDisplayed()
        rule.onNodeWithText("Made-up paragraph 12.", substring = true)
            .performScrollTo().assertIsDisplayed()
        text(ACCEPT).assertIsDisplayed().assertHeightIsAtLeast(50.dp)
        text(DECLINE).assertIsDisplayed().assertHeightIsAtLeast(50.dp)
    }

    /**
     * Checks that on a short screen with the largest text the notice can still be read, because
     * the buttons then scroll with it instead of covering it.
     *
     * @throws AssertionError if text or a button cannot be reached.
     */
    @Test
    fun ux2_onAShortScreenTheNoticeAndItsButtonsScrollTogether() {
        show(
            SessionState.NoticeRequired(NOTICE, problem = ApiFailure.Other(null)),
            fontScale = 2f,
            height = 320.dp,
        )

        text("And a second one.").performScrollTo().assertIsDisplayed()
        text("Your answer could not be saved. Try again.").performScrollTo().assertIsDisplayed()
        text(ACCEPT).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(50.dp)
        text(DECLINE).performScrollTo().assertIsDisplayed().performClick()

        assertEquals(listOf("logOut"), tapped)
    }

    /**
     * Checks that on a short screen a problem is in sight as soon as it appears: when the screen
     * opens with it, when an answer that was sent from the bottom fails, and when a newer text
     * arrives. Nothing is scrolled to the message first.
     *
     * @throws AssertionError if the message is out of sight.
     */
    @Test
    fun ux2_onAShortScreenAProblemIsSeenWhenItAppears() {
        val failed = "Your answer could not be saved. Try again."
        val changed = "The notice has changed. Read the new text before you accept it."
        val old = LONG_NOTICE.copy(version = 2, paragraphs = LONG_NOTICE.paragraphs.dropLast(1))
        // As after "Continue with Google", when the acceptance fails.
        show(SessionState.NoticeRequired(old, problem = ApiFailure.Other(null)), height = 320.dp)
        text(failed).assertIsDisplayed()

        text(ACCEPT).performScrollTo()
        state = SessionState.NoticeRequired(old, accepting = true)
        text("Saving your answer").assertIsDisplayed()
        state = SessionState.NoticeRequired(old, problem = ApiFailure.Other(null))
        text(failed).assertIsDisplayed()

        text(ACCEPT).performScrollTo()
        state = SessionState.NoticeRequired(old, accepting = true)
        text("Saving your answer").assertIsDisplayed()
        state = SessionState.NoticeRequired(LONG_NOTICE, problem = ApiFailure.NoticeOutdated)
        text(changed).assertIsDisplayed()
        assertEquals(emptyList<String>(), tapped)
    }

    /**
     * Checks that the notice screen uses the light page colour in light mode.
     *
     * @throws AssertionError if the colour differs.
     */
    @Test
    fun ux1_theNoticeUsesTheLightColours() =
        assertPageColour(dark = false, LightTaxiColors, SessionState.NoticeRequired(NOTICE))

    /**
     * Checks that the notice screen uses the dark page colour in dark mode.
     *
     * @throws AssertionError if the colour differs.
     */
    @Test
    fun ux1_theNoticeUsesTheDarkColours() =
        assertPageColour(dark = true, DarkTaxiColors, SessionState.NoticeRequired(NOTICE))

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
     * Draws a screen and looks at its top corner.
     *
     * @param dark whether to use dark mode.
     * @param colors colours that the page must have.
     * @param screen the screen to draw, the login screen by default.
     * @throws AssertionError if the colour differs.
     */
    private fun assertPageColour(
        dark: Boolean,
        colors: TaxiColors,
        screen: SessionState = SessionState.LoggedOut(NOTICE),
    ) {
        show(screen, dark = dark)

        val pixel = rule.onRoot().captureToImage().toPixelMap()[2, 2]

        assertEquals(colors.bg, pixel)
    }

    /**
     * After a deletion of the account the login screen says what is known, also with the largest
     * text.
     *
     * @throws AssertionError if the line is missing.
     */
    @Test
    fun prof3_theLoginScreenSaysThatTheAccountWasDeleted() {
        show(
            SessionState.LoggedOut(NOTICE, farewell = Farewell.CHECK_DELETED),
            fontScale = 2f,
        )

        rule.onNodeWithText(
            "You were logged out. Your account may already be deleted. If you log in " +
                "again after that, a new, empty account is made.",
        ).performScrollTo().assertIsDisplayed()
    }
}
