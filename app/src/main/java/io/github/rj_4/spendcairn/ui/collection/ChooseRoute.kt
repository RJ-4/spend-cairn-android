package io.github.rj_4.spendcairn.ui.collection

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.ui.expense.PeriodKind
import io.github.rj_4.spendcairn.ui.expense.PeriodSheet
import io.github.rj_4.spendcairn.ui.expense.periodChoice
import io.github.rj_4.spendcairn.ui.expense.recentYears
import io.github.rj_4.spendcairn.ui.list.ExpenseListViewModel
import io.github.rj_4.spendcairn.ui.list.FilterScreen
import io.github.rj_4.spendcairn.ui.list.kind
import java.time.LocalDate
import kotlinx.coroutines.flow.flowOf

/**
 * The screen that chooses the expenses of a collection (COL-11), with its filter screen and panel
 * of periods. It has its own list, which starts on the current month and newest first, and does
 * not change the one of the Expenses page.
 *
 * Throws no exceptions.
 *
 * @param id ID of the collection.
 * @param expenses the user's expenses.
 * @param collections the user's collections.
 * @param onDone called when the user is done.
 * @param onGone called when the collection turns out to be deleted.
 * @param modifier changes the size or place of the screen.
 * @param today gives the current date in India.
 */
@Composable
internal fun ChooseRoute(
    id: String,
    expenses: ExpenseRepository,
    collections: CollectionRepository,
    onDone: () -> Unit,
    onGone: () -> Unit,
    modifier: Modifier,
    today: () -> LocalDate,
) {
    // Without saved state: the order here is not the one of the list.
    val list = viewModel {
        ExpenseListViewModel(expenses, saved = null, today = today, reloads = flowOf(0))
    }
    val choose = viewModel { ChooseViewModel(id, collections) }
    val state by list.state.collectAsStateWithLifecycle()
    val choice = choose.state
    var searching by rememberSaveable { mutableStateOf(false) }
    var choosingPeriod by rememberSaveable { mutableStateOf(false) }
    val search = { open: Boolean ->
        searching = open
        if (!open) list.clearSearch()
    }
    BackHandler { if (searching) search(false) else onDone() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { list.checkDate() }
    if (choice.gone) LaunchedEffect(Unit) { onGone() }
    if (choice.listStale > 0) LaunchedEffect(choice.listStale) { list.retry() }
    val position = rememberSaveable(state.filter, state.sort, saver = LazyListState.Saver) {
        LazyListState()
    }
    val draft = state.draft
    if (draft != null) {
        BackHandler(onBack = list::closeFilter)
        FilterScreen(
            draft = draft,
            onChange = list::editFilter,
            onShow = list::applyFilter,
            onClose = list::closeFilter,
            modifier = modifier,
        )
        return
    }
    ChooseScreen(
        list = state,
        choice = choice,
        searching = searching,
        position = position,
        ticked = choose::ticked,
        onTick = choose::toggle,
        actions = ChooseActions(
            onDone = onDone,
            onSearchOpen = search,
            onType = list::type,
            onSearch = list::search,
            onSearchAllTime = list::searchAllTime,
            onClearFilters = list::clearFilters,
            onEarlier = list::earlier,
            onLater = list::later,
            onChoosePeriod = { choosingPeriod = true },
            onFilter = list::openFilter,
            onSort = list::sortBy,
            onRetry = {
                list.retry()
                choose.load()
            },
            onLoadMore = list::loadMore,
            onRetryMore = list::retryMore,
        ),
        modifier = modifier,
    )
    if (choosingPeriod) {
        val filter = state.filter
        val shown =
            periodChoice(filter.period.kind, filter.back, filter.from, filter.to, state.today)
        PeriodSheet(
            selected = shown,
            kinds = PeriodKind.entries,
            years = recentYears(state.today, shown),
            today = state.today,
            onChoose = {
                choosingPeriod = false
                list.choose(it)
            },
            onDismiss = { choosingPeriod = false },
        )
    }
}
