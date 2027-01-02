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
import io.github.rj_4.spendcairn.ui.expense.PeriodChoice
import io.github.rj_4.spendcairn.ui.expense.backOn
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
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
 * Holds the expense list, its filter and its order. It loads the first page at the start, again
 * after every change of an expense (EXP-9), and when the screen comes back on another day. It never adds
 * anything up: the totals, also those of the days, are the server's. The screen that chooses the
 * expenses of a collection uses it too.
 *
 * Only one request runs at a time. A new first page cancels the one before, so that a late answer
 * for an old filter never replaces the answer for the new one.
 *
 * @property expenses the user's expenses.
 * @property saved saved state that logout empties. It keeps the order of the list when Android
 *   ends the process (LIST-7). `null` if the order is not to be kept, as when expenses are
 *   chosen for a collection.
 * @param initial which expenses it first shows. The home screen gives the one it opens the list
 *   with (HOME-5).
 * @param reloads the first page is asked for on each of its values. The screen that chooses
 *   expenses gives one value only, so that its own ticks do not start the list again.
 * @property today gives the current date in India. Tests replace it.
 */
class ExpenseListViewModel(
    private val expenses: ExpenseRepository,
    private val saved: SavedStateHandle?,
    initial: ExpenseFilter = ExpenseFilter(),
    reloads: Flow<Int> = expenses.changes,
    private val today: () -> LocalDate = { todayInIndia() },
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        ExpenseListState(today(), initial, sort = saved?.get(SORT_KEY) ?: ExpenseSort.NEWEST),
    )

    /** What the screens show. */
    val state: StateFlow<ExpenseListState> = mutableState.asStateFlow()

    private var request: Job? = null

    /** Waits for the user to stop typing. */
    private var typing: Job? = null

    init {
        viewModelScope.launch { reloads.collect { load() } }
    }

    /**
     * Asks for the first page again, for the Retry button.
     *
     * Throws no exceptions.
     */
    fun retry() = load()

    /**
     * Loads the list again if the date in India is no longer the one it was asked for on, for when
     * the screen comes back. "Current month" and the other periods that are counted from today mean other days then, and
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
     * Opens the search box (LIST-6).
     *
     * Throws no exceptions.
     */
    fun openSearch() = mutableState.update { it.copy(searching = true) }

    /**
     * Closes the search box and shows the list without a search, at once (LIST-6).
     *
     * Throws no exceptions.
     */
    fun closeSearch() {
        mutableState.update { it.copy(searching = false) }
        clearSearch()
    }

    /**
     * Keeps what is typed in the search box, and searches for it when nothing more is typed for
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
     * Empties the search box and shows the list without a search, at once.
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
        saved?.set(SORT_KEY, sort)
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
        replace(
            ExpenseFilter(
                ListPeriod.ALL_TIME,
                typed.filter.categories,
                search = typed.typed.trim(),
            ),
        )
    }

    /**
     * Shows the period that the user chose in the panel, in the same categories and with the same
     * search (LIST-1). It is counted from today.
     *
     * Throws no exceptions.
     *
     * @param choice the month, year, days or all time.
     */
    internal fun choose(choice: PeriodChoice) {
        val now = state.value
        val day = today()
        replace(now.filter.withPeriod(choice, day).copy(search = now.typed.trim()), counted = day)
    }

    /**
     * Shows the month or year before the one shown, for the arrow back. "All time" and custom
     * dates have none.
     *
     * Throws no exceptions.
     */
    fun earlier() {
        val filter = state.value.filter
        if (filter.period.kind.hasArrows) step(filter.copy(back = filter.back + 1))
    }

    /**
     * Shows the month or year after the one shown, for the arrow forward. There is none after the
     * current one.
     *
     * Throws no exceptions.
     */
    fun later() {
        val filter = state.value.filter
        if (filter.back > 0) step(filter.copy(back = filter.back - 1))
    }

    /**
     * Shows the period that an arrow leads to. The server counts `back` from today, so after
     * midnight a step from the shown period could skip one. So on a new day the tap only loads the
     * shown choice again, and the user steps from what then shows.
     *
     * Throws no exceptions.
     *
     * @param next the filter one step away.
     */
    private fun step(next: ExpenseFilter) {
        if (today() == state.value.today) {
            replace(next.copy(search = state.value.typed.trim()))
        } else {
            load()
        }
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
     * Closes the filter screen and leaves the list as it was.
     *
     * Throws no exceptions.
     */
    fun closeFilter() = mutableState.update { it.copy(draft = null) }

    /**
     * Shows what the filter screen holds, for "Show expenses". Nothing happens when it is closed.
     *
     * Throws no exceptions.
     */
    fun applyFilter() {
        replace(state.value.draft ?: return)
    }

    /**
     * Goes back to the current month and all categories, without a search and with the search box
     * closed. The order stays.
     *
     * Throws no exceptions.
     */
    fun clearFilters() = show(ExpenseFilter())

    /**
     * Shows the expenses of a filter, with the search box closed unless the filter searches. The
     * home screen calls it for a list that is already there (HOME-5).
     *
     * Throws no exceptions.
     *
     * @param filter which expenses.
     */
    fun show(filter: ExpenseFilter) =
        replace(filter, searching = filter.search.isNotEmpty(), counted = today())

    /**
     * Closes the filter screen and asks for the expenses of a filter.
     *
     * Throws no exceptions.
     *
     * @param filter which expenses.
     * @param searching whether the search box is open. It stays as it is when not given.
     * @param counted the day that the filter's `back` is counted from. Without it, it is the day of
     *   the list that is shown.
     */
    private fun replace(
        filter: ExpenseFilter,
        searching: Boolean = state.value.searching,
        counted: LocalDate = state.value.today,
    ) {
        // What was typed for the list before must not come back.
        typing?.cancel()
        mutableState.value = ExpenseListState(
            counted,
            filter,
            sort = state.value.sort,
            searching = searching,
        )
        load()
    }

    /**
     * Asks for the first page of the current filter and order. Until it arrives nothing old is shown, so that
     * no total is out of date. On a new day, a month or year chosen by name is counted again, also
     * the one of an open filter screen.
     *
     * Throws no exceptions.
     */
    private fun load() {
        request?.cancel()
        val day = today()
        mutableState.update {
            it.copy(
                today = day,
                filter = it.filter.countedAgain(it.today, day),
                draft = it.draft?.countedAgain(it.today, day),
                content = ListContent.Loading,
            )
        }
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
     * The filter with its `back` counted from another day, so that it means the same month or year.
     *
     * Throws no exceptions.
     *
     * @param counted the day that `back` was counted from.
     * @param day the current date in India.
     * @return the filter for [day].
     */
    private fun ExpenseFilter.countedAgain(counted: LocalDate, day: LocalDate): ExpenseFilter =
        copy(back = backOn(period.kind, back, counted, day))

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
