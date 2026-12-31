package io.github.rj_4.spendcairn.ui.profile

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.Account
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.FakeProfileRepository
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.session.Deletion
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Tests Profile, the screen that changes the display name and the privacy notice from there. */
class ProfileTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val profiles = FakeProfileRepository()
    private val tapped = mutableListOf<String>()
    private val deletion = MutableStateFlow(Deletion.IDLE)

    /**
     * Shows Profile on a small phone. No keyboard opens (see [WithoutKeyboard]).
     *
     * Throws no exceptions.
     *
     * @param dark whether to use dark mode.
     * @param fontScale text size setting of the phone. 2 is the largest.
     */
    private fun show(dark: Boolean = false, fontScale: Float = 1f) {
        val drafts = SavedStateHandle()
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                WithoutKeyboard {
                    TaxiTheme(dark = dark) {
                        Box(Modifier.size(360.dp, 640.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                            ProfileRoute(
                                displayName = "Asha Rao",
                                profiles = profiles,
                                drafts = drafts,
                                installedVersion = "1.0.0",
                                deletion = AccountDeletion(
                                    state = deletion,
                                    delete = {
                                        tapped += "delete"
                                        deletion.value = Deletion.SENDING
                                    },
                                    dismiss = { deletion.value = Deletion.IDLE },
                                ),
                                onLogOut = { tapped += "logOut" },
                                onClose = { tapped += "close" },
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Opens the screen of the name, types one and taps "Save name".
     *
     * @param name what is typed.
     * @throws AssertionError if a part of it is not there.
     */
    private fun save(name: String) {
        rule.onNodeWithText("Display name").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement(name)
        rule.onNodeWithText("Save name").performClick()
    }

    /**
     * Profile shows who the user is, the rows of the design without that of the admin, and
     * everything that is tapped is large enough.
     *
     * @throws AssertionError if something is missing, small or too much.
     */
    @Test
    fun prof1_prof2_showsWhoTheUserIsAndTheRows() {
        show()

        rule.onNodeWithText("as***@example.com").assertIsDisplayed()
        rule.onNodeWithText("Display name").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("Privacy notice").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("App version").assertTextContains("1.0.0")
        rule.onNodeWithText("Admin").assertDoesNotExist()
        rule.onNodeWithText("Delete account").assertHeightIsAtLeast(48.dp)
        rule.onNodeWithContentDescription("Back")
            .assertTouchWidthIsEqualTo(48.dp).assertTouchHeightIsEqualTo(48.dp).performClick()
        rule.onNodeWithText("Log out").assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(listOf("close", "logOut"), tapped)
    }

    /**
     * A new name is sent and Profile is shown again.
     *
     * @throws AssertionError if the name is not sent or the screen stays.
     */
    @Test
    fun prof1_aNewNameIsSaved() {
        show()

        save(" Asha R ")

        rule.onNodeWithText("Log out").assertIsDisplayed()
        assertEquals(listOf("Asha R"), profiles.renames)
    }

    /**
     * A name of no and of 51 characters is refused with a reason, and nothing is sent. The arrow
     * goes back to Profile without saving.
     *
     * @throws AssertionError if a reason is missing or a name is sent.
     */
    @Test
    fun prof1_aNameOfTheWrongLengthSaysWhy() {
        show()

        save("")
        rule.onNodeWithText("Enter a name.").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performTextReplacement("a".repeat(51))
        rule.onNodeWithText("Save name").performClick()
        rule.onNodeWithText("Use at most 50 characters.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()

        rule.onNodeWithText("Log out").assertIsDisplayed()
        assertEquals(emptyList<String>(), profiles.renames)
    }

    /**
     * While the name is sent the screen says so and cannot be left. A lost connection keeps the
     * typed name and offers "Retry".
     *
     * @throws AssertionError if the state is not said.
     */
    @Test
    fun prof1_app3_savingAndNoConnectionAreSaid() {
        val answer = CompletableDeferred<ApiResult<Account>>()
        profiles.onRename = { answer.await() }
        show()

        save("Asha R")
        rule.onNodeWithText("Saving").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Back").assertIsNotEnabled()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Saving").assertIsDisplayed()
        rule.runOnUiThread { answer.complete(ApiResult.Failure(ApiFailure.NoConnection)) }

        rule.onNodeWithText("Not saved. There is no connection.").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).assertTextContains("Asha R")
        rule.onNodeWithText("Retry").assertIsEnabled()
    }

    /**
     * The server's words are shown for a name that it refuses.
     *
     * @throws AssertionError if they are missing.
     */
    @Test
    fun prof1_aRefusedNameShowsTheServersWords() {
        profiles.onRename = { ApiResult.Failure(ApiFailure.InvalidName("Made-up reason.")) }
        show()

        save("Asha R")

        rule.onNodeWithText("Made-up reason.").assertIsDisplayed()
    }

    /**
     * An email address that could not be loaded says why and is asked for again. The rest of
     * Profile works meanwhile.
     *
     * @throws AssertionError if the words or "Retry" are missing.
     */
    @Test
    fun app3_aProfileThatCouldNotBeLoadedOffersRetry() {
        val answer = profiles.onProfile
        profiles.onProfile = { ApiResult.Failure(ApiFailure.NoConnection) }
        show()

        rule.onNodeWithText("Your email address could not be loaded. There is no connection.")
            .assertIsDisplayed()
        rule.onNodeWithText("Log out").performClick()
        profiles.onProfile = answer
        rule.onNodeWithText("Retry").assertHeightIsAtLeast(48.dp).performClick()

        rule.onNodeWithText("as***@example.com").assertIsDisplayed()
        assertEquals(listOf("logOut"), tapped)
    }

    /**
     * The row opens the current privacy notice, and "Back" returns to Profile.
     *
     * @throws AssertionError if the text is missing or Profile does not come back.
     */
    @Test
    fun prof2_theRowShowsThePrivacyNotice() {
        show()

        rule.onNodeWithText("Privacy notice").performClick()
        rule.onNodeWithText("Made-up text.").assertIsDisplayed()
        rule.onNodeWithText("Back").performClick()

        rule.onNodeWithText("Log out").assertIsDisplayed()
    }

    /**
     * A notice that could not be loaded says so and is asked for again.
     *
     * @throws AssertionError if the words or "Retry" are missing.
     */
    @Test
    fun prof2_app3_aNoticeThatCouldNotBeLoadedOffersRetry() {
        val answer = profiles.onNotice
        profiles.onNotice = { ApiResult.Failure(ApiFailure.NoConnection) }
        show()

        rule.onNodeWithText("Privacy notice").performClick()
        rule.onNodeWithText("The privacy notice could not be loaded.").assertIsDisplayed()
        profiles.onNotice = answer
        rule.onNodeWithText("Retry").performClick()

        rule.onNodeWithText("Made-up text.").assertIsDisplayed()
    }

    /**
     * With the largest text, in dark mode, everything on Profile and on the screen of the name
     * can be reached.
     *
     * @throws AssertionError if something cannot be reached.
     */
    @Test
    fun ux2_everythingCanBeReachedWithTheLargestText() {
        show(dark = true, fontScale = 2f)

        rule.onNodeWithText("as***@example.com").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("App version").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Log out").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Display name").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
        rule.onNodeWithText("Save name").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    /**
     * Opens the screen that deletes the account.
     *
     * @throws AssertionError if the link is not there.
     */
    private fun openDelete() {
        rule.onNodeWithText("Delete account").performScrollTo().performClick()
        rule.onNodeWithText("Delete everything?").assertIsDisplayed()
    }

    /**
     * The button of the screen, which has the same words as the link that opened it.
     *
     * Throws no exceptions.
     *
     * @return the node.
     */
    private fun deleteButton() = rule.onNode(hasText("Delete account") and hasClickAction())

    /**
     * The screen says how many expenses go, and the button works only when exactly DELETE is
     * typed. While it is sent nothing can be tapped, typed or left.
     *
     * @throws AssertionError if the button works too early or twice.
     */
    @Test
    fun prof3_theButtonDeletesOnlyAfterTypingDeleteAndOnce() {
        show()
        openDelete()

        rule.onNodeWithText("as***@example.com").assertIsDisplayed()
        rule.onNodeWithText("Your account and 3 expenses are deleted", substring = true)
            .assertIsDisplayed()
        deleteButton().assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        rule.onNode(hasSetTextAction()).performTextReplacement("delete")
        deleteButton().assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextReplacement("DELETE")
        deleteButton().assertIsEnabled().performClick()

        rule.onNodeWithText("Deleting").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Back").assertIsNotEnabled()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Delete everything?").assertIsDisplayed()
        assertEquals(listOf("delete"), tapped)
    }

    /**
     * After an unknown outcome the screen says that the account may be deleted and offers
     * "Retry". Leaving it forgets the typed word and the message.
     *
     * @throws AssertionError if it is not said, or something is kept.
     */
    @Test
    fun prof3_app3_anUnknownOutcomeIsSaidAndForgottenWhenLeft() {
        show()
        openDelete()
        rule.onNode(hasSetTextAction()).performTextReplacement("DELETE")

        rule.runOnUiThread { deletion.value = Deletion.NO_ANSWER }
        rule.onNodeWithText("No answer from the server.", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Retry").assertIsDisplayed().assertIsEnabled()
        rule.runOnUiThread { deletion.value = Deletion.FAILED }
        rule.onNodeWithText("Your account may already be deleted.", substring = true)
            .assertIsDisplayed()
        rule.runOnUiThread { deletion.value = Deletion.NOT_DELETED }
        rule.onNodeWithText("Not deleted. Something went wrong", substring = true)
            .assertIsDisplayed()
        rule.onNodeWithText("Retry").assertIsDisplayed()
        rule.runOnUiThread { deletion.value = Deletion.TOO_MANY_TRIES }
        rule.onNodeWithText("Not deleted.", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()

        openDelete()
        rule.onNodeWithText("Not deleted.", substring = true).assertDoesNotExist()
        deleteButton().assertIsNotEnabled()
    }

    /**
     * One expense, none and a number that could not be loaded each get a right sentence.
     *
     * @throws AssertionError if the words are wrong.
     */
    @Test
    fun prof3_theSentenceFitsTheNumberOfExpenses() {
        val cases = listOf(
            ApiResult.Success(Account("Asha", expenseCount = 1)) to
                "Your account and 1 expense are deleted",
            ApiResult.Success(Account("Asha", expenseCount = 0)) to "Your account is deleted",
            ApiResult.Failure(ApiFailure.NoConnection) to
                "Your account and all your expenses are deleted",
        )
        show()

        cases.forEach { (answer, words) ->
            profiles.onProfile = { answer }
            openDelete()
            rule.onNodeWithText(words, substring = true).assertIsDisplayed()
            rule.onNodeWithContentDescription("Back").performClick()
        }
    }

    /**
     * With the largest text, in dark mode, the field, the message and the button can be reached,
     * and the message is brought into view by itself.
     *
     * @throws AssertionError if something cannot be reached.
     */
    @Test
    fun prof3_ux2_deletionCanBeReachedWithTheLargestText() {
        show(dark = true, fontScale = 2f)
        openDelete()

        rule.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("DELETE")
        deleteButton().performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Delete everything?").performScrollTo().assertIsDisplayed()
        rule.runOnUiThread { deletion.value = Deletion.NO_ANSWER }

        rule.onNodeWithText("No answer from the server.", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Retry").assertIsDisplayed()
    }
}
