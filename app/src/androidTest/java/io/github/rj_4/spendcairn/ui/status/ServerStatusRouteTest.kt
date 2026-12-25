package io.github.rj_4.spendcairn.ui.status

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.Lifecycle
import io.github.rj_4.spendcairn.data.ServerStatusRepository
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * A repository that answers what the test says, and counts the questions.
 */
private class SwitchableRepository : ServerStatusRepository {
    /** The next answer. */
    @Volatile
    var reachable = true

    /** How often the server was asked. */
    val calls = AtomicInteger()

    /**
     * Gives the answer that is set now.
     *
     * Throws no exceptions.
     *
     * @return [reachable].
     */
    override suspend fun isReachable(): Boolean {
        calls.incrementAndGet()
        return reachable
    }
}

/**
 * Tests when the screen checks the server, in a real activity.
 *
 * The pause between checks runs on the clock of the test, not on the clock of the phone. So the tests
 * move that clock with `mainClock.advanceTimeBy`. Sleeping would not move it: a check that should not
 * happen would never become due, and the test could not fail.
 */
class ServerStatusRouteTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val repository = SwitchableRepository()

    /** Shows the screen with the fake repository. Throws no exceptions. */
    private fun show() {
        val viewModel = ServerStatusViewModel(repository)
        rule.setContent { TaxiTheme { ServerStatusRoute(viewModel) } }
    }

    /**
     * Waits until a text is on the screen.
     *
     * @param text the whole text.
     * @param timeoutMillis longest time to wait.
     * @throws androidx.compose.ui.test.ComposeTimeoutException if the text does not appear in time.
     */
    private fun waitFor(text: String, timeoutMillis: Long) {
        rule.waitUntil("'$text' is shown", timeoutMillis) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * Notices by itself that the server stopped.
     *
     * @throws AssertionError if the screen does not change without a tap.
     */
    @Test
    fun app3_noticesByItselfThatTheServerStopped() {
        show()
        waitFor("Server reachable", timeoutMillis = 2_000)

        repository.reachable = false
        rule.mainClock.advanceTimeBy(CHECK_INTERVAL.inWholeMilliseconds + 100)

        waitFor("Server not reachable", timeoutMillis = 2_000)
    }

    /**
     * Checks at once on return and not while away.
     *
     * @throws AssertionError if it checks while away, or not at once on return.
     */
    @Test
    fun app3_checksAtOnceOnReturnAndNotWhileAway() {
        show()
        waitFor("Server reachable", timeoutMillis = 2_000)

        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        val callsBefore = repository.calls.get()
        // Long enough for a check to become due, if the screen still checked.
        rule.mainClock.advanceTimeBy(CHECK_INTERVAL.inWholeMilliseconds + 1_000)
        assertEquals(callsBefore, repository.calls.get())

        repository.reachable = false
        val returnedAt = rule.mainClock.currentTime
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        waitFor("Server not reachable", timeoutMillis = 2_000)
        // Sooner than the next automatic check would come.
        assertTrue(rule.mainClock.currentTime - returnedAt < CHECK_INTERVAL.inWholeMilliseconds)
    }
}
