package io.github.rj_4.spendcairn.ui.collections

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.expense.PeriodKind
import io.github.rj_4.spendcairn.ui.expense.PeriodSheet
import io.github.rj_4.spendcairn.ui.expense.periodChoice
import io.github.rj_4.spendcairn.ui.list.initialOf
import java.time.LocalDate

/** The periods that the panel offers for collections (COL-5), in its order. */
private val KINDS = listOf(PeriodKind.YEAR, PeriodKind.CUSTOM, PeriodKind.ALL_TIME)

/**
 * The list of collections with its panel of periods, connected to its ViewModel.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name, for the avatar.
 * @param collections the user's collections.
 * @param drafts saved state that logout empties, which keeps the period, order and search.
 * @param onOpen called with the ID of the collection that the user taps.
 * @param onShowExpenses called when the user taps the Expenses tab.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the list.
 * @param modifier changes the size or place of the screen.
 * @param today gives the current date in India. Tests replace it.
 */
@Composable
fun CollectionsRoute(
    displayName: String,
    collections: CollectionRepository,
    drafts: SavedStateHandle,
    onOpen: (id: String) -> Unit,
    onShowExpenses: () -> Unit,
    onProfile: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    today: () -> LocalDate = { todayInIndia() },
) {
    val viewModel = viewModel { CollectionsViewModel(collections, drafts, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The app can stay in memory for days, and nothing else tells the list that the day changed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDate() }
    // Kept while a collection is open. A new period or order starts at the top.
    val position = rememberSaveable(state.filter, state.sort, saver = LazyListState.Saver) {
        LazyListState()
    }
    var choosingPeriod by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = state.searching, onBack = viewModel::closeSearch)
    CollectionsScreen(
        state = state,
        initial = initialOf(displayName),
        position = position,
        onShowExpenses = onShowExpenses,
        onEarlier = viewModel::earlier,
        onLater = viewModel::later,
        onChoosePeriod = { choosingPeriod = true },
        onSort = viewModel::sortBy,
        onOpenSearch = viewModel::openSearch,
        onCloseSearch = viewModel::closeSearch,
        onType = viewModel::type,
        onSearch = viewModel::search,
        onClearSearch = viewModel::clearSearch,
        onAllTime = viewModel::showAllTime,
        onRetry = viewModel::retry,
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
            kinds = KINDS,
            years = offeredYears(state.expenseYears, shown, state.today),
            today = state.today,
            onChoose = {
                choosingPeriod = false
                viewModel.choose(it)
            },
            onDismiss = { choosingPeriod = false },
        )
    }
}
