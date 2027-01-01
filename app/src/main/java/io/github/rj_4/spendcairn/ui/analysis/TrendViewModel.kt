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
 * Holds the Trend tab: its month and the server's days and months (ANA-2). It loads at the start,
 * again after every change of an expense (EXP-9), and when the screen comes back on another day.
 * It never adds up an amount: the server does (MON-10).
 *
 * Only one request runs at a time. A new one cancels the one before, so that a late answer for an
 * old month never replaces the answer for the new one.
 *
 * @property expenses the user's expenses.
 * @property today gives the current date in India. Tests replace it.
 */
class TrendViewModel(
    private val expenses: ExpenseRepository,
    private val today: () -> LocalDate = { todayInIndia() },
) : ViewModel() {
    private val mutableState = MutableStateFlow(TrendState(today()))

    /** What the tab shows. */
    val state: StateFlow<TrendState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        viewModelScope.launch { expenses.changes.collect { load() } }
    }

    /**
     * Asks for the trend again, for the Retry button.
     *
     * Throws no exceptions.
     */
    fun retry() = load()

    /**
     * Loads again if the date in India is no longer the one that was asked on, for when the screen
     * comes back. The days of the current month and the current month itself may differ then.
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
    fun openMonths() = mutableState.update { it.copy(choosing = true) }

    /**
     * Closes the panel of months and leaves the month as it was.
     *
     * Throws no exceptions.
     */
    fun closeMonths() = mutableState.update { it.copy(choosing = false) }

    /**
     * Shows another month, and closes the panel. The latest month that can be chosen is kept as
     * "current", so that it moves on when a new month starts.
     *
     * Throws no exceptions.
     *
     * @param month the month, not after [TrendState.latestMonth].
     */
    fun choose(month: YearMonth) {
        val latest = state.value.copy(today = today()).latestMonth
        val chosen = month.takeIf { it.isBefore(latest) }
        mutableState.update { it.copy(month = chosen, choosing = false) }
        load()
    }

    /**
     * Asks for the trend of the month. Until it arrives nothing old is shown, so that no total is
     * out of date.
     *
     * Throws no exceptions.
     */
    private fun load() {
        request?.cancel()
        mutableState.update { it.copy(today = today(), content = TrendContent.Loading) }
        val month = state.value.month
        request = viewModelScope.launch {
            val content = when (val answer = expenses.trend(month)) {
                is ApiResult.Success -> TrendContent.Loaded(answer.value)
                is ApiResult.Failure -> TrendContent.Failed(answer.failure)
            }
            mutableState.update { it.copy(content = content) }
        }
    }
}
