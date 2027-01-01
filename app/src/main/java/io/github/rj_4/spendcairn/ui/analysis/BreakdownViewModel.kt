package io.github.rj_4.spendcairn.ui.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.ReportPeriod
import io.github.rj_4.spendcairn.data.todayInIndia
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the Breakdown tab: its period and the server's breakdown (ANA-1). It loads at the start,
 * again after every change of an expense (EXP-9), and when the screen comes back on another day.
 * It never adds up, works out a percentage or the days of a period: the server does (MON-10).
 *
 * Only one request runs at a time. A new one cancels the one before, so that a late answer for an
 * old period never replaces the answer for the new one.
 *
 * @property expenses the user's expenses.
 * @property today gives the current date in India. Tests replace it.
 */
class BreakdownViewModel(
    private val expenses: ExpenseRepository,
    private val today: () -> LocalDate = { todayInIndia() },
) : ViewModel() {
    private val mutableState = MutableStateFlow(BreakdownState(today()))

    /** What the tab shows. */
    val state: StateFlow<BreakdownState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        viewModelScope.launch { expenses.changes.collect { load() } }
    }

    /**
     * Asks for the breakdown again, for the Retry button.
     *
     * Throws no exceptions.
     */
    fun retry() = load()

    /**
     * Loads again if the date in India is no longer the one that was asked on, for when the screen
     * comes back. "Current month" and the other named periods mean other days then.
     *
     * Throws no exceptions.
     */
    fun checkDate() {
        if (today() != state.value.today) load()
    }

    /**
     * Opens the panel of periods.
     *
     * Throws no exceptions.
     */
    fun openPeriods() = mutableState.update { it.copy(choosing = BreakdownChoosing.PERIOD) }

    /**
     * Opens the date range picker for a custom period.
     *
     * Throws no exceptions.
     */
    fun openDates() = mutableState.update { it.copy(choosing = BreakdownChoosing.DATES) }

    /**
     * Closes the panel or the date picker, and leaves the period as it was.
     *
     * Throws no exceptions.
     */
    fun closeChoosing() = mutableState.update { it.copy(choosing = BreakdownChoosing.NOTHING) }

    /**
     * Shows another period.
     *
     * Throws no exceptions.
     *
     * @param period the period.
     */
    fun choose(period: ReportPeriod) {
        mutableState.update { it.copy(period = period, choosing = BreakdownChoosing.NOTHING) }
        load()
    }

    /**
     * Shows the days that the user chose in the date picker.
     *
     * Throws no exceptions.
     *
     * @param from first day.
     * @param to last day, not before [from].
     */
    fun chooseDates(from: LocalDate, to: LocalDate) =
        choose(ReportPeriod(ListPeriod.CUSTOM, from, to))

    /**
     * Asks for the breakdown of the period. Until it arrives nothing old is shown, so that no
     * total is out of date.
     *
     * Throws no exceptions.
     */
    private fun load() {
        request?.cancel()
        mutableState.update { it.copy(today = today(), content = BreakdownContent.Loading) }
        val period = state.value.period
        request = viewModelScope.launch {
            val content = when (val answer = expenses.breakdown(period)) {
                is ApiResult.Success -> BreakdownContent.Loaded(answer.value)
                is ApiResult.Failure -> BreakdownContent.Failed(answer.failure)
            }
            mutableState.update { it.copy(content = content) }
        }
    }
}
