package io.github.rj_4.spendcairn.ui.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.Message
import io.github.rj_4.spendcairn.ui.expense.PeriodBar
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.list.CategoriesAndSort
import io.github.rj_4.spendcairn.ui.list.ExpenseListState
import io.github.rj_4.spendcairn.ui.list.ExpenseRow
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.list.ListContent
import io.github.rj_4.spendcairn.ui.list.More
import io.github.rj_4.spendcairn.ui.list.SearchField
import io.github.rj_4.spendcairn.ui.list.byAmount
import io.github.rj_4.spendcairn.ui.list.days
import io.github.rj_4.spendcairn.ui.list.kind
import io.github.rj_4.spendcairn.ui.list.shownPeriod
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.session.ErrorMessage
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Below this height, the period and the categories scroll with the list. */
private val LOW_SCREEN = 560.dp

/**
 * What the screen that chooses expenses calls when the user acts, apart from the ticks.
 *
 * @property onDone called for the cross and "Done".
 * @property onSearchOpen called to show or hide the search field.
 * @property onType called with the new text of the search field.
 * @property onSearch called for the keyboard's Search key.
 * @property onClearSearch called when the user empties the search.
 * @property onSearchAllTime called when the user taps "Search all time".
 * @property onClearFilters called when the user taps "Clear filters".
 * @property onEarlier called when the user taps the arrow back.
 * @property onLater called when the user taps the arrow forward.
 * @property onChoosePeriod called when the user taps the period.
 * @property onFilter called when the user taps the categories.
 * @property onSort called with the order that the user chooses.
 * @property onRetry called to ask for the first page again.
 * @property onLoadMore called when the end of the loaded expenses comes into view.
 * @property onRetryMore called to ask for a next page again.
 */
internal class ChooseActions(
    val onDone: () -> Unit,
    val onSearchOpen: (Boolean) -> Unit,
    val onType: (String) -> Unit,
    val onSearch: () -> Unit,
    val onClearSearch: () -> Unit,
    val onSearchAllTime: () -> Unit,
    val onClearFilters: () -> Unit,
    val onEarlier: () -> Unit,
    val onLater: () -> Unit,
    val onChoosePeriod: () -> Unit,
    val onFilter: () -> Unit,
    val onSort: (ExpenseSort) -> Unit,
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
    val onRetryMore: () -> Unit,
)

/**
 * The expense list with ticks, which chooses the expenses of a collection (COL-11), with the
 * collection's count and total under it.
 *
 * Throws no exceptions.
 *
 * @param list the list, as on the Expenses page.
 * @param choice the ticks and what the collection adds up to.
 * @param searching whether the search field is shown in place of the title.
 * @param position where the list is scrolled to.
 * @param ticked says whether an expense is in the collection.
 * @param onTick called with the expense that the user taps.
 * @param actions the other things the user can do.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun ChooseScreen(
    list: ExpenseListState,
    choice: ChooseState,
    searching: Boolean,
    position: LazyListState,
    ticked: (Expense) -> Boolean,
    onTick: (Expense) -> Unit,
    actions: ChooseActions,
    modifier: Modifier = Modifier,
) {
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val focus = LocalFocusManager.current
    val content = list.content
    val filter = list.filter
    val period = shownPeriod(filter, content)
    val top: @Composable () -> Unit = {
        PeriodBar(
            title = period,
            arrows = filter.period.kind.hasArrows,
            laterEnabled = filter.back > 0,
            onEarlier = actions.onEarlier,
            onLater = actions.onLater,
            onChoose = {
                focus.clearFocus()
                actions.onChoosePeriod()
            },
        )
        CategoriesAndSort(filter, actions.onFilter, list.sort, actions.onSort)
        HorizontalDivider(thickness = 2.dp, color = TaxiTheme.colors.rule)
    }
    val row: @Composable (Expense, String?) -> Unit = { expense, date ->
        ExpenseRow(
            expense,
            largeText,
            onOpen = { onTick(expense) },
            date = date,
            ticked = ticked(expense),
        )
    }
    Column(
        modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        if (searching) {
            Search(list.typed, actions)
        } else {
            val title = choice.name?.let { stringResource(R.string.choose_title, it) }
                ?: stringResource(R.string.choose_title_unnamed)
            ScreenHeader(title, actions.onDone) {
                IconButton(onClick = { actions.onSearchOpen(true) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = stringResource(R.string.choose_search),
                        tint = TaxiTheme.colors.ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val topScrolls = largeText || maxHeight < LOW_SCREEN
            Column {
                if (!topScrolls) top()
                LazyColumn(state = position, modifier = Modifier.fillMaxSize()) {
                    if (topScrolls) item(key = "top") { Column { top() } }
                    when (content) {
                        ListContent.Loading -> item(key = "loading") {
                            Spinner(Modifier.fillParentMaxWidth().padding(top = 96.dp))
                        }
                        is ListContent.Failed -> item(key = "failed") {
                            LoadFailed(content.failure, actions.onRetry)
                        }
                        is ListContent.Loaded -> if (content.expenses.isEmpty()) {
                            item(key = "empty") { Empty(filter, period, actions) }
                        } else {
                            if (list.sort.byAmount) {
                                byAmount(content.expenses, list.today, largeText, {}) { it, date ->
                                    row(it, date)
                                }
                            } else {
                                days(content, list.today, largeText, {}) { row(it, null) }
                            }
                            if (content.latest.nextCursor != null) {
                                item(key = "more") {
                                    More(content, actions.onLoadMore, actions.onRetryMore)
                                }
                            }
                        }
                    }
                }
            }
        }
        choice.problem?.let { Problem(it) }
        if (!keyboardOpen) Footer(choice, largeText, actions.onDone)
    }
}

/**
 * The search field in place of the title, with the arrow that closes it. It takes the cursor when
 * it opens.
 *
 * Throws no exceptions.
 *
 * @param typed what is typed.
 * @param actions what the field and the arrow call.
 */
@Composable
private fun Search(typed: String, actions: ChooseActions) {
    val cursor = remember { FocusRequester() }
    LaunchedEffect(Unit) { cursor.requestFocus() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 6.dp, end = 18.dp),
    ) {
        IconButton(onClick = { actions.onSearchOpen(false) }) {
            Icon(
                painter = painterResource(R.drawable.ic_back),
                contentDescription = stringResource(R.string.choose_search_close),
                tint = TaxiTheme.colors.ink,
                modifier = Modifier.size(22.dp),
            )
        }
        SearchField(
            typed,
            actions.onType,
            actions.onSearch,
            actions.onClearSearch,
            Modifier.weight(1f).padding(vertical = 4.dp).focusRequester(cursor),
        )
    }
}

/**
 * What a list without expenses says.
 *
 * Throws no exceptions.
 *
 * @param filter which expenses the list shows.
 * @param period what the period is called.
 * @param actions what the buttons call.
 */
@Composable
private fun Empty(filter: ExpenseFilter, period: String, actions: ChooseActions) {
    val searched = filter.search.isNotEmpty()
    val filtered = searched || filter.categories.isNotEmpty()
    Message(
        title = stringResource(R.string.list_none_title),
        text = stringResource(
            if (filtered) R.string.choose_none_filtered else R.string.choose_none,
            period,
        ),
        button = when {
            searched -> stringResource(R.string.search_all_time)
            filtered -> stringResource(R.string.list_clear_filters)
            else -> null
        },
        onClick = if (searched) actions.onSearchAllTime else actions.onClearFilters,
    )
}

/**
 * Says which tick was not saved and why. TalkBack reads it when it appears.
 *
 * Throws no exceptions.
 *
 * @param problem the tick.
 */
@Composable
private fun Problem(problem: TickProblem) {
    val why = stringResource(
        when (problem.failure) {
            ApiFailure.NoConnection -> R.string.not_saved_offline
            is ApiFailure.RateLimited -> R.string.not_saved_too_many
            else -> R.string.not_saved_other
        },
    )
    ErrorMessage(
        stringResource(R.string.choose_failed, problem.description, why),
        Modifier.padding(horizontal = 6.dp),
    )
}

/**
 * The collection's count and total, as the server last said, and "Done". With large text the
 * button goes under them. TalkBack reads the count and total after each tick.
 *
 * Throws no exceptions.
 *
 * @param choice what the collection adds up to.
 * @param largeText whether the button goes under the total.
 * @param onDone called when the user taps "Done".
 */
@Composable
private fun Footer(choice: ChooseState, largeText: Boolean, onDone: () -> Unit) {
    val colors = TaxiTheme.colors
    val name = choice.name
    val count = choice.count
    val done: @Composable () -> Unit = {
        Button(onClick = onDone, shape = Corners, modifier = Modifier.heightIn(min = 50.dp)) {
            Text(
                stringResource(R.string.choose_done),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
    HorizontalDivider(color = colors.line)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        if (name != null && count != null) {
            val words =
                pluralStringResource(R.plurals.choose_count, count.expenseCount, name, count.expenseCount)
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.mute, fontSize = 14.sp)) { appendLine(words) }
                    withStyle(SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold)) {
                        append(formatAmount(count.myExpenseAmount))
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
                modifier = Modifier
                    .then(if (largeText) Modifier.fillMaxWidth() else Modifier.weight(1f))
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        done()
    }
}
