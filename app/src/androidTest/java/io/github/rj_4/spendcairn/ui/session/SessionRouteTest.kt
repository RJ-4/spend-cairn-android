package io.github.rj_4.spendcairn.ui.session

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.platform.app.InstrumentationRegistry
import io.github.rj_4.spendcairn.data.Account
import io.github.rj_4.spendcairn.data.AccountRepository
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.AuthRepository
import io.github.rj_4.spendcairn.data.FakeCollectionRepository
import io.github.rj_4.spendcairn.data.FakeExpenseRepository
import io.github.rj_4.spendcairn.data.FakePaymentModeStore
import io.github.rj_4.spendcairn.data.FakeProfileRepository
import io.github.rj_4.spendcairn.data.GoogleSignInResult
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.data.StoredExpenses
import io.github.rj_4.spendcairn.data.SummaryFilter
import io.github.rj_4.spendcairn.data.madeUpExpense
import io.github.rj_4.spendcairn.data.madeUpPage
import io.github.rj_4.spendcairn.data.madeUpSummary
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.WithoutKeyboard
import io.github.rj_4.spendcairn.ui.listTitle
import io.github.rj_4.spendcairn.ui.openExpenses
import io.github.rj_4.spendcairn.ui.tab
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Finds every text in a saved state, also in the bundles inside it.
 *
 * Throws no exceptions.
 *
 * @return the texts.
 */
@Suppress("DEPRECATION") // Bundle.get is the only way to read a value of an unknown type.
private fun Bundle.texts(): List<String> = keySet().flatMap { key ->
    when (val value = get(key)) {
        is Bundle -> value.texts()
        is String -> listOf(value)
        else -> emptyList()
    }
}

/** Stands for the ViewModel of a signed-in screen: it keeps what it was first given. */
private class Held(val forUser: String) : ViewModel()

/** A server and a phone that answer what the test says, and record what was asked of them. */
private class FakeSession : AuthRepository, AccountRepository {
    @Volatile var token = false
    @Volatile var login: ApiResult<Unit> = ApiResult.Success(Unit)
    @Volatile var account: ApiResult<Account> =
        ApiResult.Success(Account("Asha", noticeVersion = 1, acceptedNoticeVersion = 1))
    @Volatile var currentNotice: ApiResult<Notice> =
        ApiResult.Success(Notice(1, "Privacy notice", listOf("Made-up text.")))
    val asked = mutableListOf<String>()

    /**
     * Says whether there is a token.
     *
     * Throws no exceptions.
     *
     * @return [token].
     */
    override suspend fun hasSession() = token

    /**
     * Gives a made-up token while there is one.
     *
     * Throws no exceptions.
     *
     * @return the token, or `null`.
     */
    override suspend fun token() = "made-up-token".takeIf { token }

    /**
     * Gives a made-up one-time value.
     *
     * Throws no exceptions.
     *
     * @return the value.
     */
    override suspend fun newNonce(): ApiResult<String> = ApiResult.Success("made-up-nonce")

    /**
     * Records the login and gives the answer that the test set.
     *
     * Throws no exceptions.
     *
     * @param idToken the token.
     * @return [login].
     */
    override suspend fun logIn(idToken: String): ApiResult<Unit> {
        asked += "logIn $idToken"
        if (login is ApiResult.Success) token = true
        return login
    }

    /** Records a logout. Throws no exceptions. */
    override suspend fun logOut() {
        asked += "logOut"
        token = false
    }

    /** Records that the token was deleted. Throws no exceptions. */
    override suspend fun forgetSession() {
        asked += "forgetSession"
        token = false
    }

    /**
     * Gives the account that the test set.
     *
     * Throws no exceptions.
     *
     * @return [account].
     */
    override suspend fun me() = account

    /**
     * Records the deletion and succeeds.
     *
     * Throws no exceptions.
     *
     * @param token the token that it was sent with.
     * @return success.
     */
    override suspend fun delete(token: String): ApiResult<Unit> {
        asked += "delete"
        return ApiResult.Success(Unit)
    }

    /**
     * Gives the notice that the test set.
     *
     * Throws no exceptions.
     *
     * @return [currentNotice].
     */
    override suspend fun notice() = currentNotice

    /**
     * Records the acceptance. After it the account has accepted that version.
     *
     * Throws no exceptions.
     *
     * @param version the accepted version.
     * @return success.
     */
    override suspend fun acceptNotice(version: Int): ApiResult<Unit> {
        asked += "accept $version"
        account = ApiResult.Success(Account("Asha", noticeVersion = 1, acceptedNoticeVersion = version))
        return ApiResult.Success(Unit)
    }
}

/**
 * Tests that the buttons of the screens reach the ViewModel, in a real activity with a fake server
 * and a fake Google sign-in.
 */
class SessionRouteTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val server = FakeSession()
    private val expenses = FakeExpenseRepository()
    private val profiles = FakeProfileRepository()
    private val collections = FakeCollectionRepository(expenses)

    /**
     * Makes the ViewModel of the session with the fakes.
     *
     * Throws no exceptions.
     *
     * @param drafts saved state of the signed-in screens, as Android gives it back.
     * @return the ViewModel.
     */
    private fun session(drafts: SavedStateHandle = SavedStateHandle()) =
        SessionViewModel(
            server, server, expenses, profiles, collections, drafts, FakePaymentModeStore(),
        ) {
            server.asked += "clearGoogle"
        }

    /**
     * Shows the screens with the fakes. No keyboard opens (see [WithoutKeyboard]).
     *
     * Throws no exceptions.
     */
    private fun open() {
        val viewModel = session()
        rule.setContent {
            WithoutKeyboard {
                TaxiTheme {
                    SessionRoute(viewModel, { GoogleSignInResult.IdToken("made-up") }, "0.1.0")
                }
            }
        }
    }

    /**
     * Waits for a text and taps it.
     *
     * @param text the whole text of a button.
     * @throws androidx.compose.ui.test.ComposeTimeoutException if the text does not appear in time.
     */
    private fun tap(text: String) {
        waitFor(text)
        rule.onNodeWithText(text).performClick()
    }

    /**
     * Waits until a text is on the screen.
     *
     * @param text the whole text.
     * @throws androidx.compose.ui.test.ComposeTimeoutException if the text does not appear in time.
     */
    private fun waitFor(text: String) {
        rule.waitUntil("'$text' is shown", 5_000) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * Logs in with the Google button and out with "Log out".
     *
     * @throws AssertionError if a button does not reach the ViewModel.
     */
    @Test
    fun auth6_logsInWithTheGoogleButtonAndOutWithLogOut() {
        open()

        tap("Continue with Google")
        waitFor("Expenses")
        rule.onNodeWithContentDescription("Profile").performClick()
        tap("Log out")

        waitFor("Continue with Google")
        assertEquals(listOf("logIn made-up", "logOut", "clearGoogle"), server.asked)
    }

    /**
     * Returns to the login screen from "not open".
     *
     * @throws AssertionError if the button does not reach the ViewModel.
     */
    @Test
    fun auth3_useAnotherAccountReturnsToTheLoginScreen() {
        server.login = ApiResult.Failure(ApiFailure.NotOpen)
        open()

        tap("Continue with Google")
        tap("Use another account")

        waitFor("Continue with Google")
        assertEquals(listOf("logIn made-up", "forgetSession", "clearGoogle"), server.asked)
    }

    /**
     * Shows the notice to a user who accepted an older one, and accepts it on the tap only.
     *
     * @throws AssertionError if it is accepted without the tap, or the tap does not reach the
     *   ViewModel.
     */
    @Test
    fun auth5_anAccountWithoutTheCurrentNoticeAcceptsWithTheButton() {
        server.token = true
        server.account = ApiResult.Success(Account("Asha", noticeVersion = 1))
        open()

        waitFor("I am 18 or older, and I accept")
        rule.waitForIdle()
        assertEquals(emptyList<String>(), server.asked)
        tap("I am 18 or older, and I accept")

        waitFor("Expenses")
        assertEquals(listOf("accept 1"), server.asked)
    }

    /**
     * Logs out from the notice without accepting it.
     *
     * @throws AssertionError if the button does not reach the ViewModel, or something is accepted.
     */
    @Test
    fun auth5_notAcceptingTheNoticeLogsOut() {
        server.token = true
        server.account = ApiResult.Success(Account("Asha", noticeVersion = 1))
        open()

        tap("Do not accept and log out")

        waitFor("Continue with Google")
        assertEquals(listOf("logOut", "clearGoogle"), server.asked)
    }

    /**
     * Asks again after "Retry".
     *
     * @throws AssertionError if the button does not reach the ViewModel.
     */
    @Test
    fun app3_retryAsksTheServerAgain() {
        server.currentNotice = ApiResult.Failure(ApiFailure.NoConnection)
        open()
        waitFor("No connection")

        server.currentNotice = ApiResult.Success(Notice(1, "Privacy notice", emptyList()))
        tap("Retry")

        waitFor("Continue with Google")
    }

    /**
     * A ViewModel of a signed-in screen does not survive the logout, so the next account gets a
     * new one and never sees what the earlier one held.
     *
     * @throws AssertionError if the next account sees the earlier user's ViewModel.
     */
    @Test
    fun app4_theNextAccountNeverGetsTheEarlierUsersViewModel() {
        server.token = true
        val session = session()
        rule.setContent {
            TaxiTheme {
                SessionRoute(
                    session,
                    { GoogleSignInResult.IdToken("made-up") },
                    "0.1.0",
                    signedIn = { name, _ ->
                        val held = viewModel { Held(name) }
                        // A new screen of the same user would still show the same ViewModel.
                        val shown = remember { "Held for ${held.forUser}" }
                        Text(shown)
                    },
                )
            }
        }
        waitFor("Held for Asha")

        session.logOut()
        waitFor("Continue with Google")
        server.account =
            ApiResult.Success(Account("Ravi", noticeVersion = 1, acceptedNoticeVersion = 1))
        tap("Continue with Google")

        waitFor("Held for Ravi")
    }

    /**
     * What is typed in the form is part of what Android keeps when it ends the process, so the
     * form comes back with it, and a retry has the same ID.
     *
     * @throws AssertionError if the typed text is not in the saved state.
     */
    @Test
    fun app3_theTypedExpenseIsPartOfWhatAndroidKeeps() {
        server.token = true
        val factory = viewModelFactory {
            initializer {
                SessionViewModel(
                    server, server, expenses, profiles, collections, createSavedStateHandle(),
                    FakePaymentModeStore(),
                ) {}
            }
        }
        rule.setContent {
            TaxiTheme {
                SessionRoute(viewModel(factory = factory), { GoogleSignInResult.Cancelled }, "0.1.0")
            }
        }
        waitFor("Expenses")
        rule.onNodeWithContentDescription("Add expense").performClick()
        rule.onNodeWithText("Description").performTextInput("Made-up auto ride")
        rule.waitForIdle()

        val kept = Bundle()
        rule.runOnUiThread {
            InstrumentationRegistry.getInstrumentation()
                .callActivityOnSaveInstanceState(rule.activity, kept)
        }

        assertTrue(kept.texts().any { "Made-up auto ride" in it })
    }

    /**
     * Waits until the user is in, and goes from Home to the list.
     *
     * @throws androidx.compose.ui.test.ComposeTimeoutException if the bar does not appear in time.
     */
    private fun openList() {
        waitFor("Expenses")
        rule.openExpenses()
    }

    /**
     * Opens the form with the add button, over the screen that is shown.
     *
     * @throws androidx.compose.ui.test.ComposeTimeoutException if the bar does not appear in time.
     * @throws AssertionError if it has no add button.
     */
    private fun openForm() {
        waitFor("Expenses")
        rule.onNodeWithContentDescription("Add expense").performClick()
        waitFor("Save expense")
    }

    /**
     * From the list an expense is added with the form. The list then shows it, with the totals
     * that the server sends after the change (EXP-9). A tap on its row opens it (EXP-6).
     *
     * @throws AssertionError if the expense or the new total is missing, or the row does not open
     *   the expense.
     */
    @Test
    fun exp9_anAddedExpenseIsInTheListWithTheServersNewTotals() {
        server.token = true
        val storage = StoredExpenses(expenses)
        // The totals are not what the listed expenses add up to, so the app cannot have made them.
        expenses.onList = { _, _ ->
            val listed = storage.stored.values.toTypedArray()
            val mine = if (listed.isEmpty()) "52423.50" else "52999.00"
            ApiResult.Success(madeUpPage(*listed, mine = mine))
        }
        open()
        openList()
        waitFor("\u20B952,423.50")

        openForm()
        rule.onNodeWithText("Bill amount").performTextInput("180")
        rule.onNodeWithText("Description").performTextInput("Made-up auto ride")
        tap("Save expense")

        waitFor("\u20B952,999")
        rule.onNodeWithText("Save expense").assertDoesNotExist()
        rule.onNodeWithText("Made-up auto ride").assertIsDisplayed().performClick()
        waitFor("Save changes")
        rule.onNodeWithText("Made-up auto ride").assertIsDisplayed()
    }

    /**
     * Turning the phone keeps the open form with what was typed, and the filter of the list behind
     * it. Back then returns to that list, and not out of the app.
     *
     * @throws AssertionError if text or the filter is lost, or the list is asked for once more.
     */
    @Test
    fun app3_turningThePhoneKeepsTheFormAndBackReturnsToTheFilteredList() {
        server.token = true
        val asked = mutableListOf<ListPeriod>()
        expenses.onList = { filter, _ ->
            asked += filter.period
            ApiResult.Success(madeUpPage(madeUpExpense()))
        }
        val viewModel = session()
        val screens: @Composable () -> Unit = {
            WithoutKeyboard {
                TaxiTheme { SessionRoute(viewModel, { GoogleSignInResult.Cancelled }, "0.1.0") }
            }
        }
        rule.setContent(screens)
        openList()
        val year = todayInIndia().year.toString()
        // The stored expenses answer with December 2026 for every period.
        tap("December 2026")
        rule.onNode(hasText("Year") and isSelectable()).performClick()
        rule.onNodeWithContentDescription(year).performClick()
        openForm()
        rule.onNodeWithText("Description").performTextInput("Made-up auto ride")
        rule.waitForIdle()

        rule.activityRule.scenario.recreate()
        rule.activityRule.scenario.onActivity { it.setContent(content = screens) }

        rule.onNodeWithText("Description").assertTextContains("Made-up auto ride")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.onNodeWithText("Made-up lunch").assertIsDisplayed()
        rule.onNodeWithText("Save expense").assertDoesNotExist()
        assertEquals(listOf(ListPeriod.CURRENT_MONTH, ListPeriod.CURRENT_YEAR), asked)
    }

    /**
     * A session that ends while the form is open leaves nothing of it for the next login: that one
     * starts on Home, the list is asked for again, and the form is empty (APP-4).
     *
     * @throws AssertionError if the form or its text comes back.
     */
    @Test
    fun app4_aSessionThatEndsInTheFormLeavesTheNextLoginAnEmptyOne() {
        server.token = true
        var lists = 0
        expenses.onList = { _, _ ->
            lists++
            ApiResult.Success(madeUpPage())
        }
        open()
        openList()
        openForm()
        rule.onNodeWithText("Description").performTextInput("Made-up auto ride")
        rule.waitForIdle()

        expenses.sessionFailures.tryEmit(ApiFailure.Unauthenticated)
        tap("Continue with Google")

        waitFor("Expenses")
        rule.onNodeWithText("Save expense").assertDoesNotExist()
        rule.onNode(tab("Home")).assertIsSelected()
        openList()
        openForm()
        rule.onAllNodesWithText("Made-up auto ride").assertCountEquals(0)
        assertEquals(2, lists)
    }

    /**
     * The chosen screen is there again after Android ended the process, for the user who is still
     * in. When the session is gone by then, the next login starts on Home, because it may be
     * another account (APP-4).
     *
     * @throws AssertionError if the screen is lost too early or kept too long.
     */
    @Test
    fun app3_app4_theChosenScreenIsKeptForTheSameUserOnly() {
        server.token = true
        val app = RestartableApp()
        openList()

        app.restartProcess()
        waitFor("Expenses")
        rule.onNode(tab("Expenses")).assertIsSelected()

        server.token = false
        app.restartProcess()
        tap("Continue with Google")

        waitFor("Expenses")
        rule.onNode(tab("Home")).assertIsSelected()
    }

    /**
     * The app in the activity, which the test can end and start again as Android does with a
     * process. No keyboard opens (see [WithoutKeyboard]).
     *
     * Creating it shows the screens.
     */
    private inner class RestartableApp {
        private var drafts = SavedStateHandle()
        private var viewModel = session(drafts)
        private val screens: @Composable () -> Unit = {
            WithoutKeyboard {
                TaxiTheme {
                    SessionRoute(viewModel, { GoogleSignInResult.IdToken("made-up") }, "0.1.0")
                }
            }
        }

        init {
            rule.setContent(screens)
        }

        /**
         * Leaves what is left when Android ends the process: a new ViewModel with a copy of the
         * saved state, and the activity's own saved state.
         *
         * Throws no exceptions.
         */
        fun restartProcess() {
            rule.waitForIdle()
            drafts = SavedStateHandle(drafts.keys().associateWith { drafts.get<Any>(it) })
            viewModel = session(drafts)
            rule.activityRule.scenario.recreate()
            rule.activityRule.scenario.onActivity { it.setContent(content = screens) }
        }
    }

    /**
     * Ends the process of a user whose session is over by the time the app starts again, and logs
     * in another account.
     *
     * @param app the running app.
     * @throws androidx.compose.ui.test.ComposeTimeoutException if the login or the bar after it
     *   does not appear in time.
     */
    private fun continueAsAnotherAccount(app: RestartableApp) {
        server.account = ApiResult.Failure(ApiFailure.Unauthenticated)
        app.restartProcess()
        waitFor("Continue with Google")
        server.account =
            ApiResult.Success(Account("Ravi", noticeVersion = 1, acceptedNoticeVersion = 1))
        tap("Continue with Google")
        rule.waitUntil("Ravi is in", 5_000) {
            rule.onAllNodesWithText("Continue with Google").fetchSemanticsNodes().isEmpty()
        }
        rule.waitForIdle()
    }

    /**
     * The form that one account left open is not there for the next one, also when Android ended
     * the process in between (APP-4).
     *
     * @throws AssertionError if the next account starts in the form.
     */
    @Test
    fun app4_theNextAccountNeverGetsTheFormThatWasLeftOpen() {
        server.token = true
        val app = RestartableApp()
        openForm()

        continueAsAnotherAccount(app)

        rule.onNodeWithText("Save expense").assertDoesNotExist()
        rule.onNode(tab("Home")).assertIsSelected()
    }

    /**
     * The same for the form of a stored expense, which belongs to the earlier account (APP-4).
     *
     * @throws AssertionError if the next account starts in the form of that expense.
     */
    @Test
    fun app4_theNextAccountNeverGetsTheExpenseThatWasBeingEdited() {
        server.token = true
        StoredExpenses(expenses).put()
        val app = RestartableApp()
        openList()
        tap("Made-up lunch")
        waitFor("Save changes")

        continueAsAnotherAccount(app)

        rule.onNodeWithText("Save changes").assertDoesNotExist()
        rule.onNode(tab("Home")).assertIsSelected()
    }

    /**
     * A date picker that one account left open is not there when the next one opens the form
     * (APP-4).
     *
     * @throws AssertionError if the next account's form opens with the date picker.
     */
    @Test
    fun app4_theNextAccountNeverGetsTheDatePickerThatWasLeftOpen() {
        server.token = true
        val app = RestartableApp()
        openForm()
        rule.onNodeWithText("Other date").performClick()
        waitFor("OK")

        continueAsAnotherAccount(app)
        rule.onNodeWithText("OK").assertDoesNotExist()
        openForm()

        rule.onNodeWithText("OK").assertDoesNotExist()
    }

    /**
     * The user who is still in gets the open form back after Android ended the process (APP-3).
     *
     * @throws AssertionError if the form or what was typed is lost.
     */
    @Test
    fun app3_theSameUserGetsTheOpenFormBack() {
        server.token = true
        val app = RestartableApp()
        openForm()
        rule.onNodeWithText("Description").performTextInput("Made-up auto ride")
        rule.onNodeWithText("Other date").performClick()
        waitFor("OK")

        app.restartProcess()

        waitFor("OK")
        rule.onNodeWithText("Save expense").assertExists()
        rule.onNodeWithText("Description").assertTextContains("Made-up auto ride")
    }

    /**
     * The period and the view of Home survive the form and the other screen, and the next login
     * starts with neither (APP-4).
     *
     * @throws AssertionError if they are lost too early or kept too long.
     */
    @Test
    fun home1_home3_thePeriodAndViewAreKeptUntilLogout() {
        server.token = true
        val asked = mutableListOf<SummaryFilter>()
        expenses.onSummary = { filter ->
            asked += filter
            ApiResult.Success(madeUpSummary())
        }
        expenses.onList = { _, _ -> ApiResult.Success(madeUpPage()) }
        val session = session()
        rule.setContent {
            WithoutKeyboard {
                TaxiTheme { SessionRoute(session, { GoogleSignInResult.IdToken("made-up") }, "0.1.0") }
            }
        }
        waitFor("December 2026")
        rule.onNodeWithContentDescription("Previous period").performClick()
        rule.onNode(hasText("Total paid") and isSelectable()).performClick()

        openList()
        rule.onNode(tab("Home")).performClick()
        openForm()
        rule.onNodeWithContentDescription("Close").performClick()

        rule.onNode(hasText("Total paid") and isSelectable()).assertIsSelected()
        assertEquals(listOf(SummaryFilter(), SummaryFilter(back = 1)), asked)

        session.logOut()
        tap("Continue with Google")

        waitFor("December 2026")
        rule.onNode(hasText("My expenses") and isSelectable()).assertIsSelected()
        assertEquals(SummaryFilter(), asked.last())
    }

    /**
     * The avatar opens Profile, a saved name shows on Profile and as the initial of the avatar at
     * once, and the arrow goes back to the screen that the user came from.
     *
     * @throws AssertionError if the old name stays or another screen is shown.
     */
    @Test
    fun prof1_aSavedNameIsShownAtOnceAndBackReturnsToTheList() {
        server.token = true
        open()
        openList()
        rule.onNodeWithContentDescription("Profile").assert(hasText("A")).performClick()

        rule.onNodeWithText("Display name").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("Ravi Kumar")
        rule.onNodeWithText("Save name").performClick()

        waitFor("Log out")
        rule.onAllNodesWithText("Ravi Kumar").assertCountEquals(2)
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNode(listTitle).assertIsDisplayed()
        rule.onNodeWithContentDescription("Profile").assert(hasText("R"))
    }

    /**
     * Profile and the typed name are there again after Android ended the process, for the user
     * who is still in. The next account gets neither (APP-4).
     *
     * @throws AssertionError if they are lost too early or kept too long.
     */
    @Test
    fun app3_app4_theTypedNameIsKeptForTheSameUserOnly() {
        server.token = true
        val app = RestartableApp()
        waitFor("Expenses")
        rule.onNodeWithContentDescription("Profile").performClick()
        rule.onNodeWithText("Display name").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("Made-up Name")

        app.restartProcess()
        waitFor("Save name")
        rule.onNode(hasSetTextAction()).assertTextContains("Made-up Name")

        continueAsAnotherAccount(app)
        rule.onNode(tab("Home")).assertIsSelected()
        rule.onNodeWithContentDescription("Profile").performClick()
        rule.onAllNodesWithText("Made-up Name").assertCountEquals(0)
        rule.onNodeWithText("Log out").assertExists()
    }

    /**
     * A save that needs a new privacy notice shows the notice. Accepting it returns to the name,
     * with what was typed.
     *
     * @throws AssertionError if another screen is shown or the text is lost.
     */
    @Test
    fun priv2_prof1_theTypedNameIsThereAfterANewNoticeIsAccepted() {
        server.token = true
        profiles.onRename = {
            profiles.failures.tryEmit(ApiFailure.NoticeRequired)
            ApiResult.Failure(ApiFailure.NoticeRequired)
        }
        open()
        waitFor("Expenses")
        rule.onNodeWithContentDescription("Profile").performClick()
        rule.onNodeWithText("Display name").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("Made-up Name")
        rule.onNodeWithText("Save name").performClick()

        tap("I am 18 or older, and I accept")

        waitFor("Save name")
        rule.onNode(hasSetTextAction()).assertTextContains("Made-up Name")
        assertEquals(listOf("accept 1"), server.asked)
    }

    /**
     * Deleting the account from Profile leads to the login screen, and forgets the Google account
     * choice. The next account does not find the screen or what was typed (PROF-3, APP-4).
     *
     * @throws AssertionError if a button does not reach the ViewModel, or something is left.
     */
    @Test
    fun prof3_deletingTheAccountEndsOnTheLoginScreen() {
        server.token = true
        open()
        waitFor("Expenses")
        rule.onNodeWithContentDescription("Profile").performClick()
        rule.onNodeWithText("Delete account").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performScrollTo().performTextInput("DELETE")

        rule.onNode(hasText("Delete account") and hasClickAction()).performScrollTo()
            .performClick()

        waitFor("Continue with Google")
        rule.onNodeWithText("Your account is deleted.").assertExists()
        assertEquals(listOf("delete", "forgetSession", "clearGoogle"), server.asked)
        tap("Continue with Google")
        waitFor("Expenses")
        rule.onNodeWithText("Delete everything?").assertDoesNotExist()
        rule.onNode(tab("Home")).assertIsSelected()
    }
}
