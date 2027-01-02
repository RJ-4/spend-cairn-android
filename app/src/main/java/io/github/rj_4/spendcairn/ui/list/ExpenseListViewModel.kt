package io.github.rj_4.spendcairn.ui.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpensePage
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.todayInIndia
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How long after the last typed character the search starts, in milliseconds. */
internal const val SEARCH_DELAY_MILLIS = 500L

/** The most characters of a search, as the server takes them. */
private const val LONGEST_SEARCH = 200

/** Key of the order of the list in the saved state. */
private const val SORT_KEY = "listSort"

/**
 * Holds the expense list, its filter and its order. It loads the first page at the start, again after every
 * change of an expense (EXP-9), and when the screen comes back on another day. It never adds
 * anything up: the totals, also those of the days, are the server's.
 *
 * Only one request runs at a time. A new first page cancels the one before, so that a late answer
 * for an old filter never replaces the answer for the new one.
 *
 * @property expenses the user's expenses.
 * @property saved saved state that logout empties. It keeps the order of the list when Android
 *   ends the process (LIST-7).
 * @param initial which expenses it first shows. The home screen gives the one it opens the list
 *   with (HOME-5).
 * @property today gives the current date in India. Tests replace it.
 */
class ExpenseListViewModel(
    private val expenses: ExpenseRepository,
    private val saved: SavedStateHandle,
    initial: ExpenseFilter = ExpenseFilter(),
    private val today: () -> LocalDate = { todayInIndia() },
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        ExpenseListState(today(), initial, sort = saved[SORT_KEY] ?: ExpenseSort.NEWEST),
    )

    /** What the screens show. */
    val state: StateFlow<ExpenseListState> = mutableState.asStateFlow()

    private var request: Job? = null

    /** Waits for the user to stop typing. */
    private var typing: Job? = null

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
     * Keeps what is typed in the search field, and searches for it when nothing more is typed for
     * half a second (LIST-6). Characters after the 200th are dropped.
     *
     * Throws no exceptions.
     *
     * @param text the text of the field.
     */
    fun type(text: String) {
        // Counted as the server counts, so that a character of two halves is never cut in two.
        val typed = if (text.codePointCount(0, text.length) <= LONGEST_SEARCH) {
            text
        } else {
            text.substring(0, text.offsetByCodePoints(0, LONGEST_SEARCH))
        }
        typing?.cancel()
        mutableState.update { it.copy(typed = typed) }
        typing = viewModelScope.launch {
            delay(SEARCH_DELAY_MILLIS)
            search()
        }
    }

    /**
     * Searches at once for what is typed, for the Search key of the keyboard. Nothing is asked
     * for if the list shows that search already.
     *
     * Throws no exceptions.
     */
    fun search() {
        typing?.cancel()
        val wanted = state.value.typed.trim()
        if (wanted == state.value.filter.search) return
        mutableState.update { it.copy(filter = it.filter.copy(search = wanted)) }
        load()
    }

    /**
     * Empties the search field and shows the list without a search, at once.
     *
     * Throws no exceptions.
     */
    fun clearSearch() {
        type("")
        search()
    }

    /**
     * Shows the list in another order, from its first page (LIST-7). The filter stays, and what
     * was just typed is searched for with it. Nothing happens if the list has that order already.
     *
     * Throws no exceptions.
     *
     * @param sort the order.
     */
    fun sortBy(sort: ExpenseSort) {
        if (sort == state.value.sort) return
        typing?.cancel()
        saved[SORT_KEY] = sort
        mutableState.update {
            it.copy(sort = sort, filter = it.filter.copy(search = it.typed.trim()))
        }
        load()
    }

    /**
     * Searches all time for what is typed, in the same categories, for the button under "No
     * expenses found".
     *
     * Throws no exceptions.
     */
    fun searchAllTime() {
        val typed = state.value
        show(
            ExpenseFilter(
                ListPeriod.ALL_TIME,
                typed.filter.categories,
                search = typed.typed.trim(),
            ),
        )
    }

    /**
     * Opens the filter screen with the filter of the list.
     *
     * Throws no exceptions.
     */
    fun openFilter() {
        // What was just typed goes along.
        search()
        mutableState.update { it.copy(draft = it.filter) }
    }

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
     * Goes back to the current month and all categories, without a search. The order stays.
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
        // What was typed for the list before must not come back.
        typing?.cancel()
        mutableState.value =
            ExpenseListState(state.value.today, filter, sort = state.value.sort)
        load()
    }

    /**
     * Asks for the first page of the current filter and order. Until it arrives nothing old is shown, so that
     * no total is out of date.
     *
     * Throws no exceptions.
     */
    private fun load() {
        request?.cancel()
        mutableState.update { it.copy(today = today(), content = ListContent.Loading) }
        val filter = state.value.filter
        val sort = state.value.sort
        request = viewModelScope.launch {
            setContent(
                when (val answer = expenses.list(filter, sort = sort)) {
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
        val sort = state.value.sort
        request = viewModelScope.launch {
            setContent(
                when (val answer = expenses.list(filter, after = shown.latest, sort = sort)) {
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
