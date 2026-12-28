package io.github.rj_4.spendcairn.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.todayInIndia
import java.time.LocalDate

/**
 * The expense list with its filter screen and date picker, connected to their ViewModel. It is the
 * first screen after login.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name, for the avatar.
 * @param expenses the user's expenses.
 * @param onAdd called when the user taps the add button.
 * @param onOpen called with the ID of the expense that the user taps.
 * @param onLogOut called when the user chooses "Log out".
 * @param modifier changes the size or place of the screen.
 * @param today gives the current date in India. Tests replace it.
 */
@Composable
fun ExpenseListRoute(
    displayName: String,
    expenses: ExpenseRepository,
    onAdd: () -> Unit,
    onOpen: (id: String) -> Unit,
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier,
    today: () -> LocalDate = { todayInIndia() },
) {
    val viewModel = viewModel { ExpenseListViewModel(expenses, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The app can stay in memory for days, and nothing else tells the list that the day changed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDate() }
    // Kept while the form or the filter screen is open. A new filter starts at the top.
    val position = rememberSaveable(state.filter, saver = LazyListState.Saver) { LazyListState() }
    val draft = state.draft
    when {
        draft == null -> ExpenseListScreen(
            state = state,
            initial = initialOf(displayName),
            position = position,
            onFilter = viewModel::openFilter,
            onClearFilters = viewModel::clearFilters,
            onRetry = viewModel::retry,
            onLoadMore = viewModel::loadMore,
            onRetryMore = viewModel::retryMore,
            onAdd = onAdd,
            onOpen = onOpen,
            onLogOut = onLogOut,
            modifier = modifier,
        )
        state.choosingDates -> {
            BackHandler(onBack = viewModel::closeDates)
            DatesScreen(
                from = draft.from,
                to = draft.to,
                onChosen = { from, to ->
                    viewModel.editFilter(ExpenseFilter(ListPeriod.CUSTOM, draft.categories, from, to))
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
