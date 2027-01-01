package io.github.rj_4.spendcairn.ui.analysis

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.ReportPeriod
import io.github.rj_4.spendcairn.data.todayInIndia
import io.github.rj_4.spendcairn.ui.expense.Choice
import io.github.rj_4.spendcairn.ui.expense.ChoiceSheet
import io.github.rj_4.spendcairn.ui.list.DatesScreen
import io.github.rj_4.spendcairn.ui.list.initialOf
import io.github.rj_4.spendcairn.ui.list.label
import java.time.LocalDate

/**
 * The Analysis screen with its panels and its date picker, connected to its ViewModels. It has the
 * Breakdown tab only, until the other steps of the analysis are built.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name, for the avatar.
 * @param expenses the user's expenses.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the screen.
 * @param modifier changes the size or place of the screen.
 * @param today gives the current date in India. Tests replace it.
 */
@Composable
internal fun AnalysisRoute(
    displayName: String,
    expenses: ExpenseRepository,
    onProfile: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    today: () -> LocalDate = { todayInIndia() },
) {
    val shared = viewModel { AnalysisViewModel() }
    val analysis by shared.state.collectAsStateWithLifecycle()
    val viewModel = viewModel { BreakdownViewModel(expenses, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The app can stay in memory for days, and nothing else tells the screen that the day changed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDate() }
    // Kept while the form or another screen is open. A new period or view starts at the top.
    val scroll = rememberSaveable(state.period, analysis.view, saver = ScrollState.Saver) {
        ScrollState(0)
    }
    if (state.choosing == BreakdownChoosing.DATES) {
        BackHandler(onBack = viewModel::closeChoosing)
        DatesScreen(
            from = state.period.from,
            to = state.period.to,
            onChosen = viewModel::chooseDates,
            onClose = viewModel::closeChoosing,
            modifier = modifier,
        )
        return
    }
    AnalysisScreen(
        initial = initialOf(displayName),
        onProfile = onProfile,
        bottomBar = bottomBar,
        modifier = modifier,
    ) {
        BreakdownScreen(
            state = state,
            view = analysis.view,
            scroll = scroll,
            onChoosePeriod = viewModel::openPeriods,
            onChooseView = shared::openViews,
            onRetry = viewModel::retry,
        )
    }
    if (state.choosing == BreakdownChoosing.PERIOD) {
        ChoiceSheet(stringResource(R.string.filter_period), viewModel::closeChoosing) {
            ListPeriod.entries.forEach { period ->
                Choice(stringResource(period.label), period == state.period.period) {
                    if (period == ListPeriod.CUSTOM) {
                        viewModel.openDates()
                    } else {
                        viewModel.choose(ReportPeriod(period))
                    }
                }
            }
        }
    }
    if (analysis.choosingView) {
        ChoiceSheet(stringResource(R.string.analysis_view), shared::closeViews) {
            AnalysisView.entries.forEach { view ->
                Choice(stringResource(view.label), view == analysis.view) { shared.show(view) }
            }
        }
    }
}
