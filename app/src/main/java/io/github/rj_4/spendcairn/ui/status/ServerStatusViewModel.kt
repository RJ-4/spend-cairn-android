package io.github.rj_4.spendcairn.ui.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.rj_4.spendcairn.data.ServerStatusRepository
import io.github.rj_4.spendcairn.data.httpServerStatusRepository
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What the app knows about the server. */
enum class ServerStatus {
    /** No answer yet, or the user asked again. */
    Checking,

    /** The server answered that it works. */
    Reachable,

    /** The server could not be reached, or did not answer that it works. */
    Unreachable,
}

/** Time between the end of one check and the start of the next automatic one. */
val CHECK_INTERVAL = 5.seconds

/**
 * Holds the state of the server status screen.
 *
 * @property repository asks the server.
 */
class ServerStatusViewModel(private val repository: ServerStatusRepository) : ViewModel() {
    private val mutableStatus = MutableStateFlow(ServerStatus.Checking)

    /** The latest answer. */
    val status: StateFlow<ServerStatus> = mutableStatus.asStateFlow()

    // Holds at most one tap that the checking loop has not yet answered.
    private val taps = Channel<Unit>(Channel.CONFLATED)
    private var runningCheck: Job? = null

    /**
     * Checks now because the user asked, and shows that it is checking. A check that is already
     * running is cancelled, so that its older answer is never shown. The loop of [keepChecking] does
     * the new check, so nothing is sent after the screen has left.
     *
     * Throws no exceptions.
     */
    fun checkAgain() {
        mutableStatus.value = ServerStatus.Checking
        taps.trySend(Unit)
        // Cancelled here and not later, so that an answer that has just arrived is dropped too.
        runningCheck?.cancel()
    }

    /**
     * Checks now, and then every [CHECK_INTERVAL] or as soon as the user asks, until the caller is
     * cancelled. The screen calls this only while it is in front, so a phone in the pocket sends
     * nothing. The last answer stays visible during an automatic check.
     *
     * @return never returns.
     * @throws kotlin.coroutines.cancellation.CancellationException when the caller is cancelled.
     */
    suspend fun keepChecking(): Nothing {
        while (true) {
            // The check that starts now answers any earlier tap.
            taps.tryReceive()
            coroutineScope { runningCheck = launch { check() } }
            withTimeoutOrNull(CHECK_INTERVAL) { taps.receive() }
        }
    }

    /**
     * Asks the repository once and stores the answer.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun check() {
        mutableStatus.value =
            if (repository.isReachable()) ServerStatus.Reachable else ServerStatus.Unreachable
    }

    /** Creates this ViewModel for the real app. */
    companion object {
        /**
         * Makes the factory that Android uses to create the ViewModel.
         *
         * @param serverUrl address of the server, ending with `/`.
         * @return a factory. It throws [IllegalArgumentException] when it creates the ViewModel if
         *   the address is not valid.
         */
        fun factory(serverUrl: String): ViewModelProvider.Factory = viewModelFactory {
            initializer { ServerStatusViewModel(httpServerStatusRepository(serverUrl)) }
        }
    }
}
