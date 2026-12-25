package io.github.rj_4.spendcairn.ui.status

import io.github.rj_4.spendcairn.data.ServerStatusRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A repository that answers what the test says, and counts the questions.
 *
 * @property reachable the next answer.
 * @property takes how long an answer takes, in test time.
 */
private class FakeRepository(
    var reachable: Boolean = true,
    var takes: Duration = Duration.ZERO,
) : ServerStatusRepository {
    /** How often the server was asked. */
    var calls = 0

    /**
     * Gives the answer that was set when the question was asked.
     *
     * @return [reachable].
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun isReachable(): Boolean {
        calls++
        val answer = reachable
        delay(takes)
        return answer
    }
}

/** Tests the state of the server status screen, with test time. */
@OptIn(ExperimentalCoroutinesApi::class)
class ServerStatusViewModelTest {
    private val repository = FakeRepository()

    /**
     * Starts the automatic checks, as the screen does. They stop when the test ends.
     *
     * Throws no exceptions.
     *
     * @param viewModel the ViewModel under test.
     * @return the job that runs the checks.
     */
    private fun TestScope.startChecking(viewModel: ServerStatusViewModel) =
        backgroundScope.launch { viewModel.keepChecking() }

    /**
     * Shows checking until the first answer.
     *
     * @throws AssertionError if a state is wrong.
     */
    @Test
    fun `APP-3 shows checking until the first answer`() = runTest {
        repository.takes = 1.seconds
        val viewModel = ServerStatusViewModel(repository)
        assertEquals(ServerStatus.Checking, viewModel.status.value)

        startChecking(viewModel)
        advanceTimeBy(500.milliseconds)
        assertEquals(ServerStatus.Checking, viewModel.status.value)

        advanceTimeBy(1.seconds)
        assertEquals(ServerStatus.Reachable, viewModel.status.value)
    }

    /**
     * Notices by itself that the server stopped and came back.
     *
     * @throws AssertionError if a stopped server is not noticed.
     */
    @Test
    fun `APP-3 notices by itself that the server stopped and came back`() = runTest {
        val viewModel = ServerStatusViewModel(repository)
        startChecking(viewModel)
        runCurrent()
        assertEquals(ServerStatus.Reachable, viewModel.status.value)

        repository.reachable = false
        advanceTimeBy(CHECK_INTERVAL + 1.milliseconds)
        assertEquals(ServerStatus.Unreachable, viewModel.status.value)

        repository.reachable = true
        advanceTimeBy(CHECK_INTERVAL)
        assertEquals(ServerStatus.Reachable, viewModel.status.value)
    }

    /**
     * Checks at once on return, and not while away.
     *
     * @throws AssertionError if checks go on after the screen left.
     */
    @Test
    fun `checks at once on return, and not while away`() = runTest {
        val viewModel = ServerStatusViewModel(repository)
        val checking = startChecking(viewModel)
        runCurrent()
        checking.cancel()

        advanceTimeBy(CHECK_INTERVAL * 3)
        assertEquals(1, repository.calls)

        repository.reachable = false
        startChecking(viewModel)
        runCurrent()
        assertEquals(2, repository.calls)
        assertEquals(ServerStatus.Unreachable, viewModel.status.value)
    }

    /**
     * Checks that check again shows checking and then the new answer.
     *
     * @throws AssertionError if "Check again" does not ask the server.
     */
    @Test
    fun `APP-3 check again shows checking and then the new answer`() = runTest {
        repository.reachable = false
        val viewModel = ServerStatusViewModel(repository)
        startChecking(viewModel)
        runCurrent()
        assertEquals(ServerStatus.Unreachable, viewModel.status.value)

        repository.reachable = true
        repository.takes = 1.seconds
        viewModel.checkAgain()
        assertEquals(ServerStatus.Checking, viewModel.status.value)

        advanceTimeBy(1.seconds + 1.milliseconds)
        assertEquals(ServerStatus.Reachable, viewModel.status.value)
    }

    /**
     * Checks that the next automatic check comes one interval after a requested one.
     *
     * @throws AssertionError if the old pause still counts after a tap.
     */
    @Test
    fun `a tap starts the pause between checks again`() = runTest {
        val viewModel = ServerStatusViewModel(repository)
        startChecking(viewModel)
        advanceTimeBy(CHECK_INTERVAL - 1.seconds)

        viewModel.checkAgain()
        runCurrent()
        assertEquals(2, repository.calls)

        advanceTimeBy(CHECK_INTERVAL - 1.milliseconds)
        assertEquals(2, repository.calls)
        advanceTimeBy(2.milliseconds)
        assertEquals(3, repository.calls)
    }

    /**
     * Checks that taps at the same moment ask the server once.
     *
     * @throws AssertionError if repeated taps pile up requests.
     */
    @Test
    fun `repeated taps ask the server once`() = runTest {
        repository.takes = 1.seconds
        val viewModel = ServerStatusViewModel(repository)
        startChecking(viewModel)
        runCurrent()

        repeat(5) { viewModel.checkAgain() }
        runCurrent()

        // The check that was already running, and one new check for all the taps together.
        assertEquals(2, repository.calls)
    }

    /**
     * Checks that a tap during a check never shows the answer of that older check, which TalkBack
     * would read out.
     *
     * @throws AssertionError if the old answer is shown, even for a moment.
     */
    @Test
    fun `a tap during a check never shows the older answer`() = runTest {
        repository.takes = 3.seconds
        val viewModel = ServerStatusViewModel(repository)
        val shown = mutableListOf<ServerStatus>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.status.collect { shown += it }
        }
        startChecking(viewModel)
        advanceTimeBy(1.seconds)

        // The server stops while the first check is still waiting, and the user asks again.
        repository.reachable = false
        viewModel.checkAgain()
        advanceTimeBy(4.seconds)

        assertEquals(listOf(ServerStatus.Checking, ServerStatus.Unreachable), shown)
    }

    /**
     * Checks that a tap just before leaving sends nothing after the user has left.
     *
     * @throws AssertionError if the server is asked after the screen left.
     */
    @Test
    fun `a tap just before leaving sends nothing afterwards`() = runTest {
        repository.takes = 3.seconds
        val viewModel = ServerStatusViewModel(repository)
        val checking = startChecking(viewModel)
        advanceTimeBy(1.seconds)

        viewModel.checkAgain()
        checking.cancel()
        advanceTimeBy(CHECK_INTERVAL * 3)

        assertEquals(1, repository.calls)
    }
}
