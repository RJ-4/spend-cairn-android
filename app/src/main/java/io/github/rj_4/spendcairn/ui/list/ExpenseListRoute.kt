package io.github.rj_4.spendcairn.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.todayInIndia
import java.time.LocalDate

/**
 * The expense list with its filter screen and date picker, connected to their ViewModel.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name, for the avatar.
 * @param expenses the user's expenses.
 * @param drafts saved state that logout empties, which keeps the order of the list.
 * @param onOpen called with the ID of the expense that the user taps.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the list. The filter screen and the date picker have none.
 * @param modifier changes the size or place of the screen.
 * @param today gives the current date in India. Tests replace it.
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
) {
    val viewModel = viewModel { ExpenseListViewModel(expenses, drafts, today = today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The app can stay in memory for days, and nothing else tells the list that the day changed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDate() }
    // Kept while the form or the filter screen is open. A new filter or order starts at the top.
    val position = rememberSaveable(state.filter, state.sort, saver = LazyListState.Saver) {
        LazyListState()
    }
    val draft = state.draft
    when {
        draft == null -> ExpenseListScreen(
            state = state,
            initial = initialOf(displayName),
            position = position,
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
        state.choosingDates -> {
            BackHandler(onBack = viewModel::closeDates)
            DatesScreen(
                from = draft.from,
                to = draft.to,
                onChosen = { from, to ->
                    viewModel.editFilter(
                        draft.copy(period = ListPeriod.CUSTOM, from = from, to = to),
                    )
                    viewModel.closeDates()
                },
                onClose = viewModel::closeDates,
                modifier = modifier,
            )
        }
        else -> {
            BackHandler(onBack = viewModel::closeFilter)
            FilterScreen(
                draft = draft,
                onChange = viewModel::editFilter,
                onChooseDates = viewModel::openDates,
                onShow = viewModel::applyFilter,
                onClose = viewModel::closeFilter,
                modifier = modifier,
            )
        }
    }
}
