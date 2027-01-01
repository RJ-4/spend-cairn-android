package io.github.rj_4.spendcairn.ui.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.todayInIndia
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the Compare tab: its month, what it is compared with, and the server's comparison (ANA-3).
 * It loads at the start, again after every change of an expense (EXP-9), and when the screen comes
 * back on another day. It never works out a total, a change, a percentage or the days that count
 * (ANA-4): the server does (MON-10).
 *
 * Only one request runs at a time, as on the Trend tab.
 *
 * @property expenses the user's expenses.
 * @property today gives the current date in India. Tests replace it.
 */
class CompareViewModel(
    private val expenses: ExpenseRepository,
    private val today: () -> LocalDate = { todayInIndia() },
) : ViewModel() {
    private val mutableState = MutableStateFlow(CompareState(today()))

    /** What the tab shows. */
    val state: StateFlow<CompareState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        viewModelScope.launch { expenses.changes.collect { load() } }
    }

    /**
     * Asks for the comparison again, for the Retry button.
     *
     * Throws no exceptions.
     */
    fun retry() = load()

    /**
     * Loads again if the date in India is no longer the one that was asked on, for when the screen
     * comes back.
     *
     * Throws no exceptions.
     */
    fun checkDate() {
        if (today() != state.value.today) load()
    }

    /**
     * Opens the panel of months.
     *
     * Throws no exceptions.
     */
    fun openMonths() = mutableState.update { it.copy(choosing = CompareChoosing.MONTH) }

    /**
     * Opens the panel of what to compare with.
     *
     * Throws no exceptions.
     */
    fun openWith() = mutableState.update { it.copy(choosing = CompareChoosing.WITH) }

    /**
     * Closes the panel and leaves the choice as it was.
     *
     * Throws no exceptions.
     */
    fun closeChoosing() = mutableState.update { it.copy(choosing = CompareChoosing.NOTHING) }

    /**
     * Shows another month, compared with the month before it. The latest month that can be chosen
     * is kept as "current", so that it moves on when a new month starts.
     *
     * Throws no exceptions.
     *
     * @param month the month, not after [CompareState.latestMonth].
     */
    fun choose(month: YearMonth) {
        val latest = state.value.copy(today = today()).latestMonth
        val chosen = month.takeIf { it.isBefore(latest) }
        mutableState.update {
            it.copy(month = chosen, year = null, choosing = CompareChoosing.NOTHING)
        }
        load()
    }

    /**
     * Compares the shown month with another one, and closes the panel. The month before is not
     * sent to the server, which takes it by itself. A shown month that is no longer the current
     * one, because a new one started, is kept by its name.
     *
     * Throws no exceptions.
     *
     * @param other the month before the shown one, or the same month of an earlier year.
     */
    fun compareWith(other: YearMonth) {
        val now = today()
        mutableState.update {
            val shown = it.shownMonth
            val year = if (other == shown.minusMonths(1)) null else YearComparison(shown, other)
            it.copy(
                today = now,
                month = it.month ?: shown.takeIf { month -> month.isBefore(YearMonth.from(now)) },
                year = year,
                choosing = CompareChoosing.NOTHING,
            )
        }
        load()
    }

    /**
     * Asks for the comparison. Until it arrives nothing old is shown, so that no total is out of
     * date. When the current month is shown and a new one started, it is compared with the month
     * before again, because the chosen year is of the old month.
     *
     * Throws no exceptions.
     */
    private fun load() {
        request?.cancel()
        val now = today()
        mutableState.update {
            val newMonth = it.month == null && YearMonth.from(now) != YearMonth.from(it.today)
            it.copy(
                today = now,
                year = if (newMonth) null else it.year,
                content = CompareContent.Loading,
            )
        }
        val month = state.value.year?.month ?: state.value.month
        val with = state.value.year?.with
        request = viewModelScope.launch {
            val content = when (val answer = expenses.comparison(month, with)) {
                is ApiResult.Success -> CompareContent.Loaded(answer.value)
                is ApiResult.Failure -> CompareContent.Failed(answer.failure)
            }
            mutableState.update { it.copy(content = content) }
        }
    }
}
