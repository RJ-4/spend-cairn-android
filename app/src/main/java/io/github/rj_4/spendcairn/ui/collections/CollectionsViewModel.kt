package io.github.rj_4.spendcairn.ui.collections

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.CollectionFilter
import io.github.rj_4.spendcairn.data.CollectionPeriod
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.expense.PeriodChoice
import io.github.rj_4.spendcairn.ui.expense.back
import io.github.rj_4.spendcairn.ui.expense.backOn
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How long after the last typed character the search starts, in milliseconds. */
internal const val COLLECTIONS_SEARCH_DELAY_MILLIS = 500L

/** The most characters of a search, as the server takes them. */
private const val LONGEST_SEARCH = 200

// Keys of what is kept in the saved state.
private const val PERIOD_KEY = "collectionsPeriod"
private const val BACK_KEY = "collectionsBack"
private const val COUNTED_KEY = "collectionsCounted"
private const val FROM_KEY = "collectionsFrom"
private const val TO_KEY = "collectionsTo"
private const val SORT_KEY = "collectionsSort"
private const val TYPED_KEY = "collectionsSearch"
private const val SEARCHING_KEY = "collectionsSearching"

/**
 * Holds the list of collections, its period, order and search. It loads the list at the start,
 * again after every change of an expense or a collection, and when the screen comes back on another
 * day. It adds nothing up and sorts nothing: the server's answer is shown as it is.
 *
 * Only one request runs at a time. A new one cancels the one before, so that a late answer for an
 * old period never replaces the answer for the new one.
 *
 * @property collections the user's collections.
 * @property saved saved state that logout empties. It keeps the period, order and search when
 *   Android ends the process.
 * @property today gives the current date in India. Tests replace it.
 */
class CollectionsViewModel(
    private val collections: CollectionRepository,
    private val saved: SavedStateHandle,
    private val today: () -> LocalDate = { todayInIndia() },
) : ViewModel() {
    private val mutableState = MutableStateFlow(restored())

    /** What the screen shows. */
    val state: StateFlow<CollectionsState> = mutableState.asStateFlow()

    private var request: Job? = null

    /** Waits for the user to stop typing. */
    private var typing: Job? = null

    init {
        viewModelScope.launch { collections.changes.collect { load() } }
    }

    /**
     * Asks for the list again, for the Retry button.
     *
     * Throws no exceptions.
     */
    fun retry() = load()

    /**
     * Loads the list again if the date in India is no longer the one it was asked for on, for when
     * the screen comes back.
     *
     * Throws no exceptions.
     */
    fun checkDate() {
        if (today() != state.value.today) load()
    }

    /**
     * Opens the search box.
     *
     * Throws no exceptions.
     */
    fun openSearch() {
        saved[SEARCHING_KEY] = true
        mutableState.update { it.copy(searching = true) }
    }

    /**
     * Closes the search box and shows the list without a search, at once.
     *
     * Throws no exceptions.
     */
    fun closeSearch() {
        saved[SEARCHING_KEY] = false
        mutableState.update { it.copy(searching = false) }
        clearSearch()
    }

    /**
     * Keeps what is typed in the search box, and searches for it when nothing more is typed for
     * half a second (COL-9). Characters after the 200th are dropped.
     *
     * Throws no exceptions.
     *
     * @param text the text of the box.
     */
    fun type(text: String) {
        // Counted as the server counts, so that a character of two halves is never cut in two.
        val typed = if (text.codePointCount(0, text.length) <= LONGEST_SEARCH) {
            text
        } else {
            text.substring(0, text.offsetByCodePoints(0, LONGEST_SEARCH))
        }
        typing?.cancel()
        saved[TYPED_KEY] = typed
        mutableState.update { it.copy(typed = typed) }
        typing = viewModelScope.launch {
            delay(COLLECTIONS_SEARCH_DELAY_MILLIS)
            search()
        }
    }

    /**
     * Searches at once for what is typed, for the Search key of the keyboard. Nothing is asked for
     * if the list shows that search already.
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
     * Shows the list in another order (COL-8). What was just typed is searched for with it. Nothing
     * happens if the list has that order already.
     *
     * Throws no exceptions.
     *
     * @param sort the order.
     */
    fun sortBy(sort: ExpenseSort) {
        if (sort == state.value.sort) return
        saved[SORT_KEY] = sort
        mutableState.update { it.copy(sort = sort) }
        show(state.value.filter)
    }

    /**
     * Shows the period that the user chose in the panel, with the same search (COL-5). It is
     * counted from today.
     *
     * Throws no exceptions.
     *
     * @param choice the year, days or all time. The panel offers no month.
     * @throws IllegalStateException for a month.
     */
    internal fun choose(choice: PeriodChoice) {
        val period = when (choice) {
            is PeriodChoice.Year -> CollectionPeriod.CURRENT_YEAR
            is PeriodChoice.Custom -> CollectionPeriod.CUSTOM
            PeriodChoice.AllTime -> CollectionPeriod.ALL_TIME
            is PeriodChoice.Month -> error("Collections have no months")
        }
        val custom = choice as? PeriodChoice.Custom
        val day = today()
        show(CollectionFilter(period, choice.back(day), custom?.from, custom?.to), counted = day)
    }

    /**
     * Shows the year before the one shown, for the arrow back. "All time" and custom dates have
     * none.
     *
     * Throws no exceptions.
     */
    fun earlier() {
        val filter = state.value.filter
        if (filter.period == CollectionPeriod.CURRENT_YEAR) step(filter.copy(back = filter.back + 1))
    }

    /**
     * Shows the year after the one shown, for the arrow forward. There is none after the current
     * one.
     *
     * Throws no exceptions.
     */
    fun later() {
        val filter = state.value.filter
        if (filter.back > 0) step(filter.copy(back = filter.back - 1))
    }

    /**
     * Shows every collection, also the empty ones, with the same search, for the button under an
     * empty period.
     *
     * Throws no exceptions.
     */
    fun showAllTime() = show(CollectionFilter())

    /**
     * Shows the year that an arrow leads to. The server counts `back` from today, so on a new day
     * the tap only loads the shown choice again, and the user steps from what then shows.
     *
     * Throws no exceptions.
     *
     * @param next the filter one step away.
     */
    private fun step(next: CollectionFilter) {
        if (today() == state.value.today) show(next) else load()
    }

    /**
     * Shows a filter with what is typed as its search, keeps its period, and loads it.
     *
     * Throws no exceptions.
     *
     * @param filter which collections. Its search is replaced.
     * @param counted the day that the filter's `back` is counted from. Without it, it is the day of
     *   the list that is shown.
     */
    private fun show(filter: CollectionFilter, counted: LocalDate = state.value.today) {
        typing?.cancel()
        saved[PERIOD_KEY] = filter.period
        saved[FROM_KEY] = filter.from?.toEpochDay()
        saved[TO_KEY] = filter.to?.toEpochDay()
        mutableState.update {
            it.copy(today = counted, filter = filter.copy(search = it.typed.trim()))
        }
        load()
    }

    /**
     * The state as the saved state describes it, with nothing loaded yet.
     *
     * Throws no exceptions.
     *
     * @return the state.
     */
    private fun restored(): CollectionsState {
        val typed = saved.get<String>(TYPED_KEY).orEmpty()
        val filter = CollectionFilter(
            period = saved[PERIOD_KEY] ?: CollectionPeriod.ALL_TIME,
            back = saved[BACK_KEY] ?: 0,
            from = saved.get<Long>(FROM_KEY)?.let(LocalDate::ofEpochDay),
            to = saved.get<Long>(TO_KEY)?.let(LocalDate::ofEpochDay),
            search = typed.trim(),
        )
        return CollectionsState(
            // The day that the kept `back` is counted from, which load() then moves to today.
            today = saved.get<Long>(COUNTED_KEY)?.let(LocalDate::ofEpochDay) ?: today(),
            filter = filter,
            typed = typed,
            searching = saved[SEARCHING_KEY] ?: false,
            sort = saved[SORT_KEY] ?: ExpenseSort.NEWEST,
        )
    }

    /**
     * Asks for the list of the current filter and order. Until it arrives nothing old is shown, so
     * that no amount is out of date. On a new day, a year chosen by name is
     * counted again, and what is kept of it with it.
     *
     * Throws no exceptions.
     */
    private fun load() {
        request?.cancel()
        val day = today()
        mutableState.update {
            val back = backOn(it.filter.period.kind, it.filter.back, it.today, day)
            it.copy(
                today = day,
                filter = it.filter.copy(back = back),
                content = CollectionsContent.Loading,
            )
        }
        saved[BACK_KEY] = state.value.filter.back
        saved[COUNTED_KEY] = day.toEpochDay()
        val filter = state.value.filter
        val sort = state.value.sort
        request = viewModelScope.launch {
            val answer = collections.list(filter, sort)
            mutableState.update {
                when (answer) {
                    is ApiResult.Success -> it.copy(
                        content = CollectionsContent.Loaded(answer.value),
                        expenseYears = answer.value.expenseYears,
                    )
                    is ApiResult.Failure ->
                        it.copy(content = CollectionsContent.Failed(answer.failure))
                }
            }
        }
    }
}
