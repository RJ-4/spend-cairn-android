package io.github.rj_4.spendcairn.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.CollectionDetails
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpensePage
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.list.ListContent
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the screen of one collection shows. */
sealed interface CollectionContent {
    /** Waiting for the collection and its first page of expenses. */
    data object Loading : CollectionContent

    /**
     * One of the two did not arrive.
     *
     * @property failure why it did not.
     */
    data class Failed(val failure: ApiFailure) : CollectionContent

    /** The collection was deleted, so the screen closes. */
    data object Gone : CollectionContent

    /**
     * The collection with its expenses.
     *
     * @property details its name, totals and categories, as the server sent them.
     * @property list the pages of its expenses that have arrived.
     */
    data class Loaded(
        val details: CollectionDetails,
        val list: ListContent.Loaded,
    ) : CollectionContent
}

/**
 * What the screen of one collection shows.
 *
 * @property today the date in India when it was last asked for, which "Today" counts from.
 * @property content what the server answered.
 */
data class CollectionState(
    val today: LocalDate,
    val content: CollectionContent = CollectionContent.Loading,
)

/**
 * Holds one collection and its expenses, newest first (COL-10). It loads them at the start, again
 * after every change, and when the screen comes back on another day. It never adds anything up.
 *
 * Only one request runs at a time, so that a late answer never replaces a newer one.
 *
 * @property id ID of the collection.
 * @property collections the user's collections.
 * @property expenses the user's expenses.
 * @property today gives the current date in India. Tests replace it.
 */
class CollectionViewModel(
    private val id: String,
    private val collections: CollectionRepository,
    private val expenses: ExpenseRepository,
    private val today: () -> LocalDate = { todayInIndia() },
) : ViewModel() {
    private val mutableState = MutableStateFlow(CollectionState(today()))

    /** What the screen shows. */
    val state: StateFlow<CollectionState> = mutableState.asStateFlow()

    private var request: Job? = null

    /** Whether another screen of the collection is shown over this one. */
    private var held = false

    /** Whether a change arrived while [held]. */
    private var stale = false

    init {
        viewModelScope.launch {
            collections.changes.collect { if (held) stale = true else load() }
        }
    }

    /**
     * Keeps changes from loading while expenses are chosen, where every tick is one, and loads once
     * afterwards if there was a change.
     *
     * Throws no exceptions.
     *
     * @param on whether to hold back.
     */
    fun hold(on: Boolean) {
        held = on
        if (!on && stale) {
            stale = false
            load()
        }
    }

    /**
     * Asks for everything again, for the Retry button.
     *
     * Throws no exceptions.
     */
    fun retry() = load()

    /**
     * Loads again if the date in India is no longer the one it was asked for on.
     *
     * Throws no exceptions.
     */
    fun checkDate() {
        if (today() != state.value.today) load()
    }

    /**
     * Asks for the next page of expenses, when the end of the list comes into view. Nothing happens
     * if there is none, one is being asked for, or the last try failed.
     *
     * Throws no exceptions.
     */
    fun loadMore() {
        val shown = state.value.content as? CollectionContent.Loaded ?: return
        val list = shown.list
        if (list.latest.nextCursor == null || list.loadingMore || list.moreFailure != null) return
        loadAfter(shown)
    }

    /**
     * Asks again for a next page that did not arrive.
     *
     * Throws no exceptions.
     */
    fun retryMore() {
        val shown = state.value.content as? CollectionContent.Loaded ?: return
        if (shown.list.moreFailure != null) loadAfter(shown)
    }

    /**
     * Asks for the collection and the first page of its expenses.
     *
     * Throws no exceptions.
     */
    private fun load() {
        request?.cancel()
        mutableState.update { CollectionState(today()) }
        request = viewModelScope.launch {
            coroutineScope {
                val details = async { collections.collection(id) }
                val page = async { expenses.list(filter()) }
                setContent(content(details.await(), page.await()))
            }
        }
    }

    /**
     * Puts the two answers together. A collection that is gone wins over another failure.
     *
     * Throws no exceptions.
     *
     * @param details the answer about the collection.
     * @param page the answer about its expenses.
     * @return what to show.
     */
    private fun content(
        details: ApiResult<CollectionDetails>,
        page: ApiResult<ExpensePage>,
    ): CollectionContent {
        val failures = listOf(details, page).mapNotNull { (it as? ApiResult.Failure)?.failure }
        if (ApiFailure.NotFound in failures) return CollectionContent.Gone
        failures.firstOrNull()?.let { return CollectionContent.Failed(it) }
        val first = (page as ApiResult.Success).value
        return CollectionContent.Loaded(
            (details as ApiResult.Success).value,
            ListContent.Loaded(first.expenses, first, first.days.associate { it.date to it.myExpenseAmount }),
        )
    }

    /**
     * Asks for the page after the ones shown, and adds it to them.
     *
     * Throws no exceptions.
     *
     * @param shown the screen as it is, with a next page.
     */
    private fun loadAfter(shown: CollectionContent.Loaded) {
        val list = shown.list.copy(loadingMore = true, moreFailure = null)
        setContent(shown.copy(list = list))
        request = viewModelScope.launch {
            val answer = expenses.list(filter(), after = list.latest)
            val next = when (answer) {
                is ApiResult.Success -> ListContent.Loaded(
                    // An expense whose date was edited elsewhere can come a second time.
                    (list.expenses + answer.value.expenses).distinctBy { it.id },
                    answer.value,
                    list.dayTotals + answer.value.days.associate { it.date to it.myExpenseAmount },
                )
                is ApiResult.Failure -> shown.list.copy(moreFailure = answer.failure)
            }
            setContent(shown.copy(list = next))
        }
    }

    /**
     * Which expenses the screen lists: all of the collection.
     *
     * Throws no exceptions.
     *
     * @return the filter.
     */
    private fun filter() = ExpenseFilter(ListPeriod.ALL_TIME, collection = id)

    /**
     * Replaces what is shown.
     *
     * Throws no exceptions.
     *
     * @param content what to show now.
     */
    private fun setContent(content: CollectionContent) =
        mutableState.update { it.copy(content = content) }
}
