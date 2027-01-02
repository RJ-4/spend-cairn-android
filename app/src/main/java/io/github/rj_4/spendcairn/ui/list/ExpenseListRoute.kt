package io.github.rj_4.spendcairn.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.expense.PeriodKind
import io.github.rj_4.spendcairn.ui.expense.PeriodSheet
import io.github.rj_4.spendcairn.ui.expense.periodChoice
import io.github.rj_4.spendcairn.ui.expense.recentYears
import java.time.LocalDate

/**
 * The expense list with its filter screen and its panel of periods, connected to their ViewModel.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name, for the avatar.
 * @param expenses the user's expenses.
 * @param drafts saved state that logout empties, which keeps the order of the list.
 * @param onOpen called with the ID of the expense that the user taps.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the list. The filter screen has none.
 * @param modifier changes the size or place of the screen.
 * @param today gives the current date in India. Tests replace it.
 * @param onShowCollections called when the user taps the Collections tab.
 */
@Composable
fun ExpenseListRoute(
    displayName: String,
    expenses: ExpenseRepository,
    drafts: SavedStateHandle,
    onOpen: (id: String) -> Unit,
    onProfile: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    today: () -> LocalDate = { todayInIndia() },
    onShowCollections: () -> Unit = {},
) {
    val viewModel = viewModel { ExpenseListViewModel(expenses, drafts, today = today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The app can stay in memory for days, and nothing else tells the list that the day changed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDate() }
    // Kept while the form or the filter screen is open. A new filter or order starts at the top.
    val position = rememberSaveable(state.filter, state.sort, saver = LazyListState.Saver) {
        LazyListState()
    }
    var choosingPeriod by rememberSaveable { mutableStateOf(false) }
    val draft = state.draft
    if (draft != null) {
        BackHandler(onBack = viewModel::closeFilter)
        FilterScreen(
            draft = draft,
            onChange = viewModel::editFilter,
            onShow = viewModel::applyFilter,
            onClose = viewModel::closeFilter,
            modifier = modifier,
        )
        return
    }
    BackHandler(enabled = state.searching, onBack = viewModel::closeSearch)
    ExpenseListScreen(
        state = state,
        initial = initialOf(displayName),
        position = position,
        onShowCollections = onShowCollections,
        onEarlier = viewModel::earlier,
        onLater = viewModel::later,
        onChoosePeriod = { choosingPeriod = true },
        onOpenSearch = viewModel::openSearch,
        onCloseSearch = viewModel::closeSearch,
        onFilter = viewModel::openFilter,
        onClearFilters = viewModel::clearFilters,
        onType = viewModel::type,
        onSearch = viewModel::search,
        onClearSearch = viewModel::clearSearch,
        onSearchAllTime = viewModel::searchAllTime,
        onSort = viewModel::sortBy,
        onRetry = viewModel::retry,
        onLoadMore = viewModel::loadMore,
        onRetryMore = viewModel::retryMore,
        onOpen = onOpen,
        onProfile = onProfile,
        bottomBar = bottomBar,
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
                viewModel.choose(it)
            },
            onDismiss = { choosingPeriod = false },
        )
    }
}
