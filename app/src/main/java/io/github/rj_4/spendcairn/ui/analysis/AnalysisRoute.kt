package io.github.rj_4.spendcairn.ui.analysis

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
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
 * The Analysis screen with its tabs, their panels and date picker, connected to its ViewModels.
 *
 * Each tab has a ViewModel of its own, made when the tab is first shown, and keeps its saved state,
 * such as the scroll position, while another tab is shown.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name, for the avatar.
 * @param expenses the user's expenses.
 * @param drafts saved state that logout empties, which keeps the chosen tab.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the screen.
 * @param modifier changes the size or place of the screen.
 * @param today gives the current date in India. Tests replace it.
 */
@Composable
internal fun AnalysisRoute(
    displayName: String,
    expenses: ExpenseRepository,
    drafts: SavedStateHandle,
    onProfile: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    today: () -> LocalDate = { todayInIndia() },
) {
    val shared = viewModel { AnalysisViewModel(drafts) }
    val analysis by shared.state.collectAsStateWithLifecycle()
    val kept = rememberSaveableStateHolder()
    val frame: @Composable (content: @Composable () -> Unit) -> Unit = { content ->
        AnalysisScreen(
            initial = initialOf(displayName),
            onProfile = onProfile,
            tab = analysis.tab,
            onTab = shared::select,
            bottomBar = bottomBar,
            modifier = modifier,
            content = content,
        )
    }
    kept.SaveableStateProvider(analysis.tab) {
        when (analysis.tab) {
            AnalysisTab.BREAKDOWN -> BreakdownTab(
                expenses = expenses,
                view = analysis.view,
                onChooseView = shared::openViews,
                modifier = modifier,
                today = today,
                frame = frame,
            )
            AnalysisTab.TREND ->
                TrendTab(expenses, analysis.view, shared::openViews, today, frame)
            AnalysisTab.COMPARE ->
                CompareTab(expenses, analysis.view, shared::openViews, today, frame)
        }
    }
    if (analysis.choosingView) {
        ChoiceSheet(stringResource(R.string.analysis_view), shared::closeViews) {
            AnalysisView.entries.forEach { view ->
                Choice(stringResource(view.label), view == analysis.view) {
                    // The shown tab starts at the top by itself. The others would restore their
                    // scroll positions whatever the view, so what they saved is dropped.
                    if (view != analysis.view) {
                        AnalysisTab.entries.filter { it != analysis.tab }.forEach(kept::removeState)
                    }
                    shared.show(view)
                }
            }
        }
    }
}

/**
 * The Breakdown tab with its panel of periods and its date picker, which takes the whole screen.
 *
 * Throws no exceptions.
 *
 * @param expenses the user's expenses.
 * @param view the shared view.
 * @param onChooseView called when the user taps the view.
 * @param modifier changes the size or place of the date picker.
 * @param today gives the current date in India.
 * @param frame the frame of the Analysis screen, around the tab's content.
 */
@Composable
private fun BreakdownTab(
    expenses: ExpenseRepository,
    view: AnalysisView,
    onChooseView: () -> Unit,
    modifier: Modifier,
    today: () -> LocalDate,
    frame: @Composable (content: @Composable () -> Unit) -> Unit,
) {
    val viewModel = viewModel { BreakdownViewModel(expenses, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The app can stay in memory for days, and nothing else tells the screen that the day changed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDate() }
    // Kept while the form or another screen is open. A new period or view starts at the top.
    val scroll = rememberSaveable(state.period, view, saver = ScrollState.Saver) {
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
    frame {
        BreakdownScreen(
            state = state,
            view = view,
            scroll = scroll,
            onChoosePeriod = viewModel::openPeriods,
            onChooseView = onChooseView,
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
}

/**
 * The Trend tab with its panel of months.
 *
 * Throws no exceptions.
 *
 * @param expenses the user's expenses.
 * @param view the shared view.
 * @param onChooseView called when the user taps the view.
 * @param today gives the current date in India.
 * @param frame the frame of the Analysis screen, around the tab's content.
 */
@Composable
private fun TrendTab(
    expenses: ExpenseRepository,
    view: AnalysisView,
    onChooseView: () -> Unit,
    today: () -> LocalDate,
    frame: @Composable (content: @Composable () -> Unit) -> Unit,
) {
    val viewModel = viewModel { TrendViewModel(expenses, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDate() }
    val scroll = rememberSaveable(state.month, view, saver = ScrollState.Saver) { ScrollState(0) }
    frame {
        TrendScreen(
            state = state,
            view = view,
            scroll = scroll,
            onChooseMonth = viewModel::openMonths,
            onChooseView = onChooseView,
            onRetry = viewModel::retry,
        )
    }
    if (state.choosing) {
        MonthSheet(
            selected = state.shownMonth,
            latest = state.latestMonth,
            onChosen = viewModel::choose,
            onDismiss = viewModel::closeMonths,
        )
    }
}

/**
 * The Compare tab with its panel of months and its panel of what to compare with.
 *
 * Throws no exceptions.
 *
 * @param expenses the user's expenses.
 * @param view the shared view.
 * @param onChooseView called when the user taps the view.
 * @param today gives the current date in India.
 * @param frame the frame of the Analysis screen, around the tab's content.
 */
@Composable
private fun CompareTab(
    expenses: ExpenseRepository,
    view: AnalysisView,
    onChooseView: () -> Unit,
    today: () -> LocalDate,
    frame: @Composable (content: @Composable () -> Unit) -> Unit,
) {
    val viewModel = viewModel { CompareViewModel(expenses, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDate() }
    val scroll = rememberSaveable(state.month, state.year, view, saver = ScrollState.Saver) {
        ScrollState(0)
    }
    frame {
        CompareScreen(
            state = state,
            view = view,
            scroll = scroll,
            onChooseMonth = viewModel::openMonths,
            onChooseWith = viewModel::openWith,
            onChooseView = onChooseView,
            onRetry = viewModel::retry,
        )
    }
    if (state.choosing == CompareChoosing.MONTH) {
        MonthSheet(
            selected = state.shownMonth,
            latest = state.latestMonth,
            onChosen = viewModel::choose,
            onDismiss = viewModel::closeChoosing,
        )
    }
    if (state.choosing == CompareChoosing.WITH) {
        ChoiceSheet(stringResource(R.string.compare_with_title), viewModel::closeChoosing) {
            state.choices.forEach { other ->
                val name = otherMonthText(other, state.shownMonth)
                Choice(stringResource(R.string.compare_with, name), other == state.shownWith) {
                    viewModel.compareWith(other)
                }
            }
        }
    }
}
