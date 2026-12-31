package io.github.rj_4.spendcairn.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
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
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.list.DatesScreen
import io.github.rj_4.spendcairn.ui.list.initialOf
import java.time.LocalDate

/**
 * The home screen with its panel of periods and its date picker, connected to their ViewModel. It
 * is the first screen after login.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name, for the avatar.
 * @param expenses the user's expenses.
 * @param onAdd called when the user taps "Add expense" for an empty period.
 * @param onCategory called with the filter for the expense list when the user taps a category.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the screen.
 * @param modifier changes the size or place of the screen.
 * @param today gives the current date in India. Tests replace it.
 */
@Composable
internal fun HomeRoute(
    displayName: String,
    expenses: ExpenseRepository,
    onAdd: () -> Unit,
    onCategory: (ExpenseFilter) -> Unit,
    onProfile: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    today: () -> LocalDate = { todayInIndia() },
) {
    val viewModel = viewModel { HomeViewModel(expenses, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The app can stay in memory for days, and nothing else tells Home that the day changed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDate() }
    // Kept while the form or the list is open. A new period starts at the top.
    val scroll = rememberSaveable(state.filter, saver = ScrollState.Saver) { ScrollState(0) }
    if (state.choosing == Choosing.DATES) {
        BackHandler(onBack = viewModel::closeChoosing)
        DatesScreen(
            from = state.filter.from,
            to = state.filter.to,
            onChosen = viewModel::chooseDates,
            onClose = viewModel::closeChoosing,
            modifier = modifier,
        )
        return
    }
    HomeScreen(
        state = state,
        initial = initialOf(displayName),
        scroll = scroll,
        onEarlier = viewModel::earlier,
        onLater = viewModel::later,
        onChoosePeriod = viewModel::openPeriods,
        onView = viewModel::show,
        onCategory = { category -> viewModel.listFilter(category)?.let(onCategory) },
        onRetry = viewModel::retry,
        onAdd = onAdd,
        onProfile = onProfile,
        bottomBar = bottomBar,
        modifier = modifier,
    )
    if (state.choosing == Choosing.PERIOD) {
        PeriodSheet(
            filter = state.filter,
            onChoose = viewModel::choose,
            onCustom = viewModel::openDates,
            onDismiss = viewModel::closeChoosing,
        )
    }
}
