package io.github.rj_4.spendcairn.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.SummaryFilter
import io.github.rj_4.spendcairn.data.SummaryPeriod
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.expense.PeriodChoice
import io.github.rj_4.spendcairn.ui.expense.back
import io.github.rj_4.spendcairn.ui.expense.backOn
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the home screen: its period, its view and the server's summary. It loads the summary at
 * the start, again after every change of an expense (EXP-9), and when the screen comes back on
 * another day. It never adds up, sorts or works out the days of a period: the server does (MON-10).
 *
 * Only one request runs at a time. A new one cancels the one before, so that a late answer for an
 * old period never replaces the answer for the new one.
 *
 * @property expenses the user's expenses.
 * @property today gives the current date in India. Tests replace it.
 */
class HomeViewModel(
    private val expenses: ExpenseRepository,
    private val today: () -> LocalDate = { todayInIndia() },
) : ViewModel() {
    private val mutableState = MutableStateFlow(HomeState(today()))

    /** What the screen shows. */
    val state: StateFlow<HomeState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        viewModelScope.launch { expenses.changes.collect { load() } }
    }

    /**
     * Asks for the summary again, for the Retry button.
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
     * Changes between "My expenses" and "Total paid" (HOME-3). The answer has both, so nothing is
     * asked.
     *
     * Throws no exceptions.
     *
     * @param view the view to show.
     */
    fun show(view: HomeView) = mutableState.update { it.copy(view = view) }

    /**
     * Opens the panel of periods.
     *
     * Throws no exceptions.
     */
    fun openPeriods() = mutableState.update { it.copy(choosing = Choosing.PERIOD) }

    /**
     * Closes the panel, and leaves the period as it was.
     *
     * Throws no exceptions.
     */
    fun closeChoosing() = mutableState.update { it.copy(choosing = Choosing.NOTHING) }

    /**
     * Shows another period (HOME-1).
     *
     * Throws no exceptions.
     *
     * @param filter the period, with its `back` counted from today.
     */
    fun choose(filter: SummaryFilter) {
        mutableState.update {
            it.copy(today = today(), filter = filter, choosing = Choosing.NOTHING)
        }
        load()
    }

    /**
     * Shows the period that the user chose in the panel. It is counted from today.
     *
     * Throws no exceptions.
     *
     * @param choice the month, year, days or all time.
     */
    internal fun choose(choice: PeriodChoice) {
        val back = choice.back(today())
        choose(
            when (choice) {
                is PeriodChoice.Month -> SummaryFilter(SummaryPeriod.CURRENT_MONTH, back)
                is PeriodChoice.Year -> SummaryFilter(SummaryPeriod.CURRENT_YEAR, back)
                is PeriodChoice.Custom ->
                    SummaryFilter(SummaryPeriod.CUSTOM, from = choice.from, to = choice.to)
                PeriodChoice.AllTime -> SummaryFilter(SummaryPeriod.ALL_TIME)
            },
        )
    }

    /**
     * Shows the month or year before the one shown, for the arrow back. "All time" and a
     * custom period have none. On another day than the one that was asked on, it only loads again (see [step]).
     *
     * Throws no exceptions.
     */
    fun earlier() {
        val filter = state.value.filter
        if (filter.period.hasEarlier) step(filter.copy(back = filter.back + 1))
    }

    /**
     * Shows the month or year after the one shown, for the arrow forward. There is none
     * after the current one. On another day than the one that was asked on, it only loads again
     * (see [step]).
     *
     * Throws no exceptions.
     */
    fun later() {
        val filter = state.value.filter
        if (filter.back > 0) step(filter.copy(back = filter.back - 1))
    }

    /**
     * Shows the period that an arrow leads to. The server counts `back` from today, so after
     * midnight at the end of a month or year, one step from the shown period could show the
     * same days again, or skip some. So on a new day the tap only loads the shown choice again,
     * and the user steps from what then shows.
     *
     * Throws no exceptions.
     *
     * @param next the period one step away from the shown one.
     */
    private fun step(next: SummaryFilter) {
        if (today() == state.value.today) choose(next) else load()
    }

    /**
     * The filter that makes the expense list show what a stone stands for: the same period and that
     * category (HOME-5). The list has the same months, years, custom dates and "All time". After
     * midnight a month or year that is counted from today may be another one than Home still
     * shows, so it goes to the list as the days of the answer. "All time" stays "All time" also
     * then, and takes in the new day.
     *
     * Throws no exceptions.
     *
     * @param category the category of the stone.
     * @return the filter, or `null` while there is no answer.
     */
    fun listFilter(category: Category): ExpenseFilter? {
        val now = state.value
        val summary = (now.content as? HomeContent.Loaded)?.summary ?: return null
        val sameDay = today() == now.today
        val categories = setOf(category)
        val named = when (now.filter.period) {
            SummaryPeriod.ALL_TIME -> ExpenseFilter(ListPeriod.ALL_TIME, categories)
            SummaryPeriod.CURRENT_MONTH -> ExpenseFilter(
                ListPeriod.CURRENT_MONTH,
                categories,
                back = now.filter.back,
            ).takeIf { sameDay }
            SummaryPeriod.CURRENT_YEAR -> ExpenseFilter(
                ListPeriod.CURRENT_YEAR,
                categories,
                back = now.filter.back,
            ).takeIf { sameDay }
            SummaryPeriod.CUSTOM -> null
        }
        return named ?: ExpenseFilter(ListPeriod.CUSTOM, categories, summary.from, summary.to)
    }

    /**
     * Asks for the summary of the period. Until it arrives nothing old is shown, so that no total
     * is out of date. On a new day, a month or year chosen by name is counted again.
     *
     * Throws no exceptions.
     */
    private fun load() {
        request?.cancel()
        val day = today()
        mutableState.update {
            val back = backOn(it.filter.period.kind, it.filter.back, it.today, day)
            it.copy(today = day, filter = it.filter.copy(back = back), content = HomeContent.Loading)
        }
        val filter = state.value.filter
        request = viewModelScope.launch {
            val content = when (val answer = expenses.summary(filter)) {
                is ApiResult.Success -> HomeContent.Loaded(answer.value)
                is ApiResult.Failure -> HomeContent.Failed(answer.failure)
            }
            mutableState.update { it.copy(content = content) }
        }
    }
}
