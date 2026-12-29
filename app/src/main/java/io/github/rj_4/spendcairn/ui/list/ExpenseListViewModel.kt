package io.github.rj_4.spendcairn.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpensePage
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.todayInIndia
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the expense list and its filter. It loads the first page at the start, again after every
 * change of an expense (EXP-9), and when the screen comes back on another day. It never adds
 * anything up: the totals, also those of the days, are the server's.
 *
 * Only one request runs at a time. A new first page cancels the one before, so that a late answer
 * for an old filter never replaces the answer for the new one.
 *
 * @property expenses the user's expenses.
 * @param initial which expenses it first shows. The home screen gives the one it opens the list
 *   with (HOME-5).
 * @property today gives the current date in India. Tests replace it.
 */
class ExpenseListViewModel(
    private val expenses: ExpenseRepository,
    initial: ExpenseFilter = ExpenseFilter(),
    private val today: () -> LocalDate = { todayInIndia() },
) : ViewModel() {
    private val mutableState = MutableStateFlow(ExpenseListState(today(), initial))

    /** What the screens show. */
    val state: StateFlow<ExpenseListState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        viewModelScope.launch { expenses.changes.collect { load() } }
    }

    /**
     * Asks for the first page again, for the Retry button.
     *
     * Throws no exceptions.
     */
    fun retry() = load()

    /**
     * Loads the list again if the date in India is no longer the one it was asked for on, for when
     * the screen comes back. Periods such as "Current month" and "Previous year" mean other days then, and
     * the server works those out.
     *
     * Throws no exceptions.
     */
    fun checkDate() {
        if (today() != state.value.today) load()
    }

    /**
     * Asks for the next page, when the end of the list comes into view. Nothing happens if there is
     * none, if one is already being asked for, or if the last try failed, which [retryMore] repeats.
     *
     * Throws no exceptions.
     */
    fun loadMore() {
        val shown = state.value.content as? ListContent.Loaded ?: return
        if (shown.latest.nextCursor == null || shown.loadingMore || shown.moreFailure != null) return
        loadAfter(shown)
    }

    /**
     * Asks again for a next page that did not arrive, for its Retry button.
     *
     * Throws no exceptions.
     */
    fun retryMore() {
        val shown = state.value.content as? ListContent.Loaded ?: return
        if (shown.moreFailure != null) loadAfter(shown)
    }

    /**
     * Opens the filter screen with the filter of the list.
     *
     * Throws no exceptions.
     */
    fun openFilter() = mutableState.update { it.copy(draft = it.filter) }

    /**
     * Keeps what the user chose on the filter screen. The list does not change yet. Nothing happens
     * when the screen is closed.
     *
     * Throws no exceptions.
     *
     * @param draft what the screen now holds.
     */
    fun editFilter(draft: ExpenseFilter) =
        mutableState.update { if (it.draft == null) it else it.copy(draft = draft) }

    /**
     * Opens the date picker over the filter screen. Nothing happens when that is closed.
     *
     * Throws no exceptions.
     */
    fun openDates() = mutableState.update { it.copy(choosingDates = it.draft != null) }

    /**
     * Closes the date picker and goes back to the filter screen.
     *
     * Throws no exceptions.
     */
    fun closeDates() = mutableState.update { it.copy(choosingDates = false) }

    /**
     * Closes the filter screen, with its date picker, and leaves the list as it was.
     *
     * Throws no exceptions.
     */
    fun closeFilter() = mutableState.update { it.copy(draft = null, choosingDates = false) }

    /**
     * Shows what the filter screen holds, for "Show expenses". Nothing happens when it is closed.
     *
     * Throws no exceptions.
     */
    fun applyFilter() {
        show(state.value.draft ?: return)
    }

    /**
     * Goes back to the current month and all categories.
     *
     * Throws no exceptions.
     */
    fun clearFilters() = show(ExpenseFilter())

    /**
     * Closes the filter screen and asks for the expenses of a filter. The home screen calls it for a
     * list that is already there (HOME-5).
     *
     * Throws no exceptions.
     *
     * @param filter which expenses.
     */
    fun show(filter: ExpenseFilter) {
        mutableState.value = ExpenseListState(state.value.today, filter)
        load()
    }

    /**
     * Asks for the first page of the current filter. Until it arrives nothing old is shown, so that
     * no total is out of date.
     *
     * Throws no exceptions.
     */
    private fun load() {
        request?.cancel()
        mutableState.update { it.copy(today = today(), content = ListContent.Loading) }
        val filter = state.value.filter
        request = viewModelScope.launch {
            setContent(
                when (val answer = expenses.list(filter)) {
                    is ApiResult.Success -> ListContent.Loaded(
                        answer.value.expenses,
                        answer.value,
                        answer.value.totalsByDate(),
                    )
                    is ApiResult.Failure -> ListContent.Failed(answer.failure)
                },
            )
        }
    }

    /**
     * Asks for the page after the ones shown, and adds it to them.
     *
     * Throws no exceptions.
     *
     * @param shown the list as it is, with a next page.
     */
    private fun loadAfter(shown: ListContent.Loaded) {
        setContent(shown.copy(loadingMore = true, moreFailure = null))
        val filter = state.value.filter
        request = viewModelScope.launch {
            setContent(
                when (val answer = expenses.list(filter, after = shown.latest)) {
                    is ApiResult.Success -> ListContent.Loaded(
                        // An expense whose date was edited elsewhere can come a second time.
                        (shown.expenses + answer.value.expenses).distinctBy { it.id },
                        answer.value,
                        // The newer figure wins for a day that both pages have.
                        shown.dayTotals + answer.value.totalsByDate(),
                    )
                    is ApiResult.Failure -> shown.copy(moreFailure = answer.failure)
                },
            )
        }
    }

    /**
     * Replaces the expenses that are shown.
     *
     * Throws no exceptions.
     *
     * @param content what to show now.
     */
    private fun setContent(content: ListContent) =
        mutableState.update { it.copy(content = content) }

    /**
     * The day totals of a page, to look up by date.
     *
     * Throws no exceptions.
     *
     * @return the server's total of each date of the page.
     */
    private fun ExpensePage.totalsByDate(): Map<LocalDate, BigDecimal> =
        days.associate { it.date to it.myExpenseAmount }
}
