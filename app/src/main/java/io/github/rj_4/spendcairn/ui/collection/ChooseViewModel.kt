package io.github.rj_4.spendcairn.ui.collection

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.CollectionCount
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.Expense
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * A tick that was not saved.
 *
 * @property description which expense.
 * @property failure why it was not saved.
 */
data class TickProblem(val description: String, val failure: ApiFailure)

/**
 * What the screen that chooses expenses shows besides the list.
 *
 * @property name the collection's name, or `null` while it is not known.
 * @property count what the collection adds up to, as the server last said, or `null` while it is
 *   not known.
 * @property ticks the expenses that were tapped here, and whether each is in the collection now.
 *   The others are as the list says.
 * @property problem the last tick that failed, until the next tap.
 * @property listStale goes up when an expense turned out to be gone, so that the list loads again.
 * @property gone whether the collection was deleted, so that the screen closes.
 */
data class ChooseState(
    val name: String? = null,
    val count: CollectionCount? = null,
    val ticks: Map<String, Boolean> = emptyMap(),
    val problem: TickProblem? = null,
    val listStale: Int = 0,
    val gone: Boolean = false,
)

/**
 * Puts expenses into a collection and takes them out, each at once (COL-11). The ticks are kept
 * here, so the list does not have to load again after one. A tick that fails is undone.
 *
 * The writes are sent one at a time, in the order of the taps, so that the last answer has the
 * newest count. One that was tapped is sent also when the screen closes first.
 *
 * @property id ID of the collection.
 * @property collections where it is stored.
 */
class ChooseViewModel(
    private val id: String,
    private val collections: CollectionRepository,
) : ViewModel() {
    /** What the screen shows. */
    var state by mutableStateOf(ChooseState())
        private set

    private val writes = Mutex()

    /** What the server last said of each tapped expense, to go back to. */
    private val stored = mutableMapOf<String, Boolean>()

    /** The number of the last tap on each expense, so that only that one is undone. */
    private val lastTap = mutableMapOf<String, Int>()

    private var taps = 0

    /** How many taps are still to be answered. */
    private var unanswered = 0

    private var closed = false

    init {
        load()
    }

    /**
     * Asks for the collection's name, count and total while the name is not known: at the start,
     * for the Retry button and after a tick that was saved.
     *
     * Throws no exceptions.
     */
    fun load() {
        if (state.name != null) return
        viewModelScope.launch {
            when (val answer = collections.collection(id)) {
                is ApiResult.Success -> state = state.copy(
                    name = answer.value.name,
                    // A tick that was answered meanwhile has the newer count.
                    count = state.count ?: CollectionCount(
                        answer.value.expenseCount,
                        answer.value.totals.myExpenseAmount,
                    ),
                )
                is ApiResult.Failure ->
                    if (answer.failure == ApiFailure.NotFound) state = state.copy(gone = true)
            }
        }
    }

    /**
     * Says whether an expense of the list is ticked.
     *
     * Throws no exceptions.
     *
     * @param expense the expense.
     * @return whether it is in the collection.
     */
    fun ticked(expense: Expense): Boolean =
        state.ticks[expense.id] ?: expense.collections.any { it.id == id }

    /**
     * Ticks or unticks an expense, and saves that.
     *
     * Throws no exceptions.
     *
     * @param expense the expense.
     */
    fun toggle(expense: Expense) {
        val wanted = !ticked(expense)
        stored.getOrPut(expense.id) { !wanted }
        val tap = ++taps
        lastTap[expense.id] = tap
        state = state.copy(ticks = state.ticks + (expense.id to wanted), problem = null)
        unanswered++
        // Started at once, so that closing the screen cannot drop it.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) {
                save(expense, wanted, tap)
                unanswered--
                announceWhenDone()
            }
        }
    }

    /** The screen is closed: the other screens may load what was ticked. Throws no exceptions. */
    override fun onCleared() {
        closed = true
        announceWhenDone()
    }

    /**
     * Announces the ticks once the screen is closed and the last one is answered, so that the
     * other screens load once.
     *
     * Throws no exceptions.
     */
    private fun announceWhenDone() {
        if (closed && unanswered == 0) collections.announceTicks()
    }

    /**
     * Sends one tick, after those before it, and takes the server's count or undoes the tick.
     *
     * @param expense the expense.
     * @param wanted whether it is to be in the collection.
     * @param tap number of the tap.
     * @throws kotlin.coroutines.cancellation.CancellationException never, as the caller cannot be
     *   cancelled.
     */
    private suspend fun save(expense: Expense, wanted: Boolean, tap: Int) = writes.withLock {
        val answer = if (wanted) {
            collections.addExpense(id, expense.id)
        } else {
            collections.removeExpense(id, expense.id)
        }
        when (answer) {
            is ApiResult.Success -> {
                stored[expense.id] = wanted
                state = state.copy(count = answer.value)
                load()
            }
            is ApiResult.Failure -> failed(expense, answer.failure, tap)
        }
    }

    /**
     * Undoes a tick that was not saved, unless the expense was tapped again since, and says so.
     * When something is gone, it finds out whether that is the expense or the collection.
     *
     * @param expense the expense.
     * @param failure why it was not saved.
     * @param tap number of the tap.
     * @throws kotlin.coroutines.cancellation.CancellationException never, as the caller cannot be
     *   cancelled.
     */
    private suspend fun failed(expense: Expense, failure: ApiFailure, tap: Int) {
        if (lastTap[expense.id] == tap) {
            state = state.copy(
                ticks = state.ticks + (expense.id to stored.getValue(expense.id)),
                problem = TickProblem(expense.description, failure),
            )
        }
        if (failure != ApiFailure.NotFound) return
        val collection = collections.collection(id)
        state = if ((collection as? ApiResult.Failure)?.failure == ApiFailure.NotFound) {
            state.copy(gone = true)
        } else {
            state.copy(listStale = state.listStale + 1)
        }
    }
}
