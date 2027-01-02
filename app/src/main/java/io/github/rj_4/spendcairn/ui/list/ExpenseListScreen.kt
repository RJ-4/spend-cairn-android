package io.github.rj_4.spendcairn.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.data.ExpenseTotals
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.ProfileButton
import io.github.rj_4.spendcairn.ui.expense.CategoryBadge
import io.github.rj_4.spendcairn.ui.expense.DAY_AND_MONTH
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.PeriodBar
import io.github.rj_4.spendcairn.ui.expense.periodTitle
import io.github.rj_4.spendcairn.ui.expense.Message
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.expense.TickBadge
import io.github.rj_4.spendcairn.ui.expense.WHOLE_DATE
import io.github.rj_4.spendcairn.ui.expense.label
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.Laila
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal
import java.time.LocalDate

/** From this text size on, things that stand side by side in the design go under each other. */
internal const val LARGE_TEXT = 1.3f

/** Below this height, the filters and totals scroll with the list, or little of it would be seen. */
private val LOW_SCREEN = 560.dp

/**
 * The expense list, as `list.png` in the design.
 *
 * Throws no exceptions.
 *
 * @param state the filter, the order, what the server answered and the date it was asked for.
 * @param initial letter of the user's avatar.
 * @param position where the list is scrolled to.
 * @param onEarlier called when the user taps the arrow back.
 * @param onLater called when the user taps the arrow forward.
 * @param onChoosePeriod called when the user taps the period.
 * @param onFilter called when the user taps the categories.
 * @param onClearFilters called when the user taps "Clear filters".
 * @param onType called with the new text of the search field.
 * @param onSearch called for the keyboard's Search key.
 * @param onClearSearch called when the user empties the search.
 * @param onSearchAllTime called when the user taps "Search all time".
 * @param onSort called with the order that the user chooses.
 * @param onRetry called to ask for the first page again.
 * @param onLoadMore called when the end of the loaded expenses comes into view.
 * @param onRetryMore called to ask for a next page again.
 * @param onOpen called with the ID of the expense that the user taps.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the list. It is left out while the keyboard is open.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun ExpenseListScreen(
    state: ExpenseListState,
    initial: String,
    position: LazyListState,
    onEarlier: () -> Unit,
    onLater: () -> Unit,
    onChoosePeriod: () -> Unit,
    onFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onType: (String) -> Unit,
    onSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onSearchAllTime: () -> Unit,
    onSort: (ExpenseSort) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryMore: () -> Unit,
    onOpen: (id: String) -> Unit,
    onProfile: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    val content = state.content
    // The app draws edge to edge, so the screen makes room for the keyboard itself. The bar stays
    // under the keyboard, where it would otherwise take room from the results.
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val focus = LocalFocusManager.current
    val top: @Composable () -> Unit = {
        val filter = state.filter
        PeriodBar(
            title = shownPeriod(filter, content),
            arrows = filter.period.kind.hasArrows,
            laterEnabled = filter.back > 0,
            onEarlier = onEarlier,
            onLater = onLater,
            onChoose = {
                // A search field that kept the cursor would bring the keyboard back.
                focus.clearFocus()
                onChoosePeriod()
            },
        )
        CategoriesAndSort(filter, onFilter, state.sort, onSort)
        Totals((content as? ListContent.Loaded)?.latest?.totals)
    }
    Column(
        modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .imePadding(),
    ) {
        Header(initial, onProfile)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val topScrolls = largeText || maxHeight < LOW_SCREEN
            Column {
                // Outside what scrolls: the keyboard can make the screen low, and a field that
                // moved into the list then would lose the cursor.
                SearchField(
                    state.typed,
                    onType,
                    onSearch,
                    onClearSearch,
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 10.dp),
                )
                if (!topScrolls) top()
                LazyColumn(state = position, modifier = Modifier.fillMaxSize()) {
                    if (topScrolls) item(key = "top") { Column { top() } }
                    when (content) {
                        ListContent.Loading -> item(key = "loading") {
                            Spinner(Modifier.fillParentMaxWidth().padding(top = 96.dp))
                        }
                        is ListContent.Failed -> item(key = "failed") {
                            LoadFailed(content.failure, onRetry)
                        }
                        is ListContent.Loaded -> if (content.expenses.isEmpty()) {
                            item(key = "empty") {
                                Empty(
                                    state.filter,
                                    shownPeriod(state.filter, content),
                                    onClearFilters,
                                    onClearSearch,
                                    onSearchAllTime,
                                )
                            }
                        } else {
                            if (state.sort.byAmount) {
                                byAmount(content.expenses, state.today, largeText, onOpen)
                            } else {
                                days(content, state.today, largeText, onOpen)
                            }
                            if (content.latest.nextCursor != null) {
                                item(key = "more") { More(content, onLoadMore, onRetryMore) }
                            }
                        }
                    }
                }
            }
        }
        if (!keyboardOpen) bottomBar()
    }
}

/**
 * The title of the screen, and the avatar that opens Profile.
 *
 * Throws no exceptions.
 *
 * @param initial letter of the avatar.
 * @param onProfile called when the user taps the avatar.
 */
@Composable
private fun Header(initial: String, onProfile: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 6.dp),
    ) {
        Text(
            text = stringResource(R.string.list_title),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 1.2.em),
            color = TaxiTheme.colors.ink,
            modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
        )
        ProfileButton(initial, onProfile, Modifier.padding(end = 6.dp))
    }
}

/**
 * The field that searches the descriptions (LIST-6), with a cross that empties it when it has
 * text. The keyboard's Search key searches at once and closes the keyboard.
 *
 * Throws no exceptions.
 *
 * @param text what is typed.
 * @param onType called with the new text.
 * @param onSearch called for the Search key.
 * @param onClear called when the user taps the cross.
 * @param modifier changes the size or place of the field.
 */
@Composable
internal fun SearchField(
    text: String,
    onType: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier,
) {
    val colors = TaxiTheme.colors
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, color = colors.ink)
    BasicTextField(
        value = text,
        onValueChange = onType,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(colors.act),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                onSearch()
                focus.clearFocus()
            },
        ),
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        decorationBox = { field ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) colors.act else colors.edge,
                        shape = Corners,
                    )
                    .heightIn(min = 48.dp)
                    .padding(start = 13.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    // With text the hint is gone, and TalkBack would read the field without a
                    // name. So the sign carries it then.
                    contentDescription =
                        if (text.isEmpty()) null else stringResource(R.string.search_hint),
                    tint = colors.mute,
                    modifier = Modifier.size(20.dp),
                )
                Box(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    if (text.isEmpty()) {
                        Text(
                            stringResource(R.string.search_hint),
                            style = style,
                            color = colors.mute,
                        )
                    }
                    field()
                }
                if (text.isEmpty()) {
                    Spacer(Modifier.width(3.dp))
                } else {
                    IconButton(onClick = onClear) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.search_clear),
                            tint = colors.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
    )
}

/**
 * What the shown period is called: by the days of the server's answer once it is there.
 *
 * Throws no exceptions.
 *
 * @param filter which expenses the list shows.
 * @param content what the server answered.
 * @return the title.
 */
@Composable
internal fun shownPeriod(filter: ExpenseFilter, content: ListContent): String {
    val answer = (content as? ListContent.Loaded)?.latest
    return periodTitle(
        filter.period.kind,
        filter.back,
        answer?.from ?: filter.from,
        answer?.to ?: filter.to,
    )
}

/**
 * The row under the period: the categories, which open their filter screen, and the order. The two
 * go under each other when they do not fit on one line, such as with large text.
 *
 * Throws no exceptions.
 *
 * @param filter which expenses the list shows.
 * @param onFilter called when the user taps the categories.
 * @param sort the order of the list.
 * @param onSort called with the order that the user chooses.
 */
@Composable
internal fun CategoriesAndSort(
    filter: ExpenseFilter,
    onFilter: () -> Unit,
    sort: ExpenseSort,
    onSort: (ExpenseSort) -> Unit,
) {
    val colors = TaxiTheme.colors
    val categories = when (filter.categories.size) {
        0 -> stringResource(R.string.list_all_categories)
        1 -> stringResource(filter.categories.single().label)
        else -> pluralStringResource(
            R.plurals.list_categories,
            filter.categories.size,
            filter.categories.size,
        )
    }
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .clickable(
                    onClickLabel = stringResource(R.string.list_change_filters),
                    role = Role.Button,
                    onClick = onFilter,
                )
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = categories,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.ink,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                painter = painterResource(R.drawable.ic_down),
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(18.dp),
            )
        }
        SortButton(sort, onSort)
    }
    HorizontalDivider(color = colors.line)
}

/**
 * The totals of all expenses that match the filter, as the server sent them (LIST-3), over a strong
 * rule. Without an answer there is only the rule. Each gets a third of the width, as in the design.
 * One that needs more gets it, and the last then goes to a further line.
 *
 * Throws no exceptions.
 *
 * @param totals the totals, or `null`.
 */
@Composable
private fun Totals(totals: ExpenseTotals?) {
    if (totals != null) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 9.dp, bottom = 7.dp),
        ) {
            val gap = 8.dp
            // In whole pixels, rounded down, or rounding could push the third one off the line.
            val third = with(LocalDensity.current) {
                ((constraints.maxWidth - 2 * gap.roundToPx()) / 3).toDp()
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                // At least a third, never a fixed one: an amount would break inside its number.
                val width = Modifier.widthIn(min = third)
                Total(R.string.list_my_expenses, totals.myExpenseAmount, width)
                Total(R.string.list_total_paid, totals.totalPaidAmount, width)
                Total(R.string.list_pending_back, totals.pendingBackAmount, width)
            }
        }
    }
    HorizontalDivider(thickness = 2.dp, color = TaxiTheme.colors.rule)
}

/**
 * One total with its name, which TalkBack reads together.
 *
 * Throws no exceptions.
 *
 * @param name the string of its name.
 * @param amount the amount.
 * @param modifier changes the size of the column.
 */
@Composable
private fun Total(name: Int, amount: BigDecimal, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(stringResource(name), style = small(), color = TaxiTheme.colors.mute)
        Text(
            text = formatAmount(amount),
            style = MaterialTheme.typography.labelLarge,
            color = TaxiTheme.colors.ink,
        )
    }
}

/**
 * Adds a heading for each day and its expenses to the list, in the order the server sent them:
 * newest or oldest first.
 *
 * Throws no exceptions.
 *
 * @param list the loaded expenses and the day totals.
 * @param today the current date in India.
 * @param largeText whether the amounts go under the description.
 * @param onOpen called with the ID of the expense that the user taps.
 * @param row shows one expense, when a screen other than the list shows it differently.
 */
internal fun LazyListScope.days(
    list: ListContent.Loaded,
    today: LocalDate,
    largeText: Boolean,
    onOpen: (id: String) -> Unit,
    row: @Composable (Expense) -> Unit = { ExpenseRow(it, largeText, onOpen) },
) {
    list.expenses.groupBy { it.date }.forEach { (date, ofDay) ->
        item(key = date.toString()) { DayHeading(date, list.dayTotals[date], today) }
        itemsIndexed(ofDay, key = { _, expense -> expense.id }) { index, expense ->
            if (index > 0) {
                HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = TaxiTheme.colors.line)
            }
            row(expense)
        }
    }
}

/**
 * Adds the expenses to the list without days, for an order by amount (LIST-7). Each row says its
 * date.
 *
 * Throws no exceptions.
 *
 * @param expenses the loaded expenses, as the server ordered them.
 * @param today the current date in India, whose year is not written.
 * @param largeText whether the amounts go under the description.
 * @param onOpen called with the ID of the expense that the user taps.
 * @param row shows one expense with its date as written, when a screen other than the list shows it
 *   differently.
 */
internal fun LazyListScope.byAmount(
    expenses: List<Expense>,
    today: LocalDate,
    largeText: Boolean,
    onOpen: (id: String) -> Unit,
    row: @Composable (Expense, String) -> Unit =
        { expense, date -> ExpenseRow(expense, largeText, onOpen, date = date) },
) {
    itemsIndexed(expenses, key = { _, expense -> expense.id }) { index, expense ->
        if (index > 0) {
            HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = TaxiTheme.colors.line)
        }
        val format = if (expense.date.year == today.year) DAY_AND_MONTH else WHOLE_DATE
        row(expense, format.format(expense.date))
    }
}

/**
 * The heading of a day, with the day's total at the end (LIST-5). The total goes under the date
 * when both do not fit on one line, so that its number never breaks. TalkBack reads all of it
 * together, as a heading, so a user can jump from day to day.
 *
 * Throws no exceptions.
 *
 * @param date the day.
 * @param total what the server says was spent that day, or `null` if it did not say.
 * @param today the current date in India.
 */
@Composable
internal fun DayHeading(date: LocalDate, total: BigDecimal?, today: LocalDate) {
    val colors = TaxiTheme.colors
    val weekday = weekdayText(date)
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.soft)
            .padding(horizontal = 18.dp, vertical = 3.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = TextStyle(
                fontFamily = Laila,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineHeight = 1.2.em,
            ),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 38.dp).alignByBaseline(),
        )
        // The number stays on the first line, also when the total takes a second one.
        FlowRow(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.weight(1f).alignByBaseline(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(end = 12.dp),
            ) {
                Text(
                    text = monthText(date, today),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.ink,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = when (date) {
                        today -> stringResource(R.string.list_today, weekday)
                        today.minusDays(1) -> stringResource(R.string.list_yesterday, weekday)
                        else -> weekday
                    },
                    style = small(),
                    color = colors.mute,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            if (total != null) {
                Text(
                    text = formatAmount(total),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.ink,
                )
            }
        }
    }
}

/**
 * One expense. It shows what the user really spent, and what was paid only when that differs.
 * TalkBack reads the row as one button. The category is written, so the badge is not the only sign.
 *
 * Throws no exceptions.
 *
 * @param expense the expense.
 * @param largeText whether the amounts go under the description, for large text.
 * @param onOpen called with its ID when the user taps it.
 * @param date the expense's date as written, for a list without days, or `null`.
 * @param alsoIn names of other collections that it is in, on the screen of a collection, or `null`.
 * @param ticked whether it is in the collection that is being filled, or `null` if the row opens
 *   the expense. With a value, the row is a checkbox and a ticked one has a tick for its badge.
 */
@Composable
internal fun ExpenseRow(
    expense: Expense,
    largeText: Boolean,
    onOpen: (id: String) -> Unit,
    date: String? = null,
    alsoIn: String? = null,
    ticked: Boolean? = null,
) {
    val colors = TaxiTheme.colors
    val tap = if (ticked == null) {
        Modifier.clickable(
            onClickLabel = stringResource(R.string.list_open),
            role = Role.Button,
        ) { onOpen(expense.id) }
    } else {
        Modifier.toggleable(ticked, role = Role.Checkbox) { onOpen(expense.id) }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(tap)
            .padding(horizontal = 18.dp)
            .heightIn(min = 56.dp)
            .padding(top = 9.dp, bottom = 7.dp),
    ) {
        if (ticked == true) TickBadge() else CategoryBadge(expense.category)
        Column(Modifier.weight(1f)) {
            Text(
                text = expense.description,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 1.25.em),
                color = colors.ink,
            )
            val about = stringResource(
                R.string.list_category_and_mode,
                stringResource(expense.category.label),
                stringResource(expense.paymentMode.label),
            )
            Text(
                text = if (date == null) about else {
                    stringResource(R.string.list_date_and_about, date, about)
                },
                style = small(),
                color = colors.mute,
            )
            if (alsoIn != null) {
                Text(
                    text = stringResource(R.string.collection_also_in, alsoIn),
                    style = small(),
                    color = colors.mute,
                )
            }
            if (expense.pendingBackAmount.signum() > 0) PendingBack(expense.pendingBackAmount)
            if (largeText) Amounts(expense, Alignment.Start)
        }
        if (!largeText) Amounts(expense, Alignment.End)
    }
}

/**
 * What is still to come back, with a clock, in words.
 *
 * Throws no exceptions.
 *
 * @param amount the amount that is pending.
 */
@Composable
private fun PendingBack(amount: BigDecimal) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_clock),
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.list_row_pending, formatAmount(amount)),
            style = small().copy(fontWeight = FontWeight.SemiBold),
            color = colors.ink,
        )
    }
}

/**
 * The amounts of an expense: the user's own, and below it the amount paid if that differs.
 *
 * Throws no exceptions.
 *
 * @param expense the expense.
 * @param alignment side that the two texts line up on.
 */
@Composable
private fun Amounts(expense: Expense, alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = formatAmount(expense.myExpenseAmount),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                lineHeight = 1.25.em,
            ),
            color = TaxiTheme.colors.ink,
        )
        if (expense.paidAmount.compareTo(expense.myExpenseAmount) != 0) {
            Text(
                text = stringResource(R.string.list_row_of, formatAmount(expense.paidAmount)),
                style = small(),
                color = TaxiTheme.colors.mute,
            )
        }
    }
}

/**
 * The end of a list with a further page. Coming into view asks for that page. If it did not
 * arrive, it says why and offers Retry.
 *
 * Throws no exceptions.
 *
 * @param list the loaded list, with a next page.
 * @param onLoadMore called to ask for the next page.
 * @param onRetryMore called when the user taps "Retry".
 */
@Composable
internal fun More(list: ListContent.Loaded, onLoadMore: () -> Unit, onRetryMore: () -> Unit) {
    val failure = list.moreFailure
    if (failure == null) {
        // Once per page: the cursor changes when the page arrives.
        LaunchedEffect(list.latest.nextCursor) { onLoadMore() }
        Spinner(Modifier.fillMaxWidth().padding(16.dp))
    } else {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(
                text = stringResource(
                    when (failure) {
                        ApiFailure.NoConnection -> R.string.list_more_no_connection
                        is ApiFailure.RateLimited -> R.string.problem_too_many_tries
                        else -> R.string.list_more_failed
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = TaxiTheme.colors.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            FootButton(stringResource(R.string.retry), onRetryMore, outlined = true)
        }
    }
}

/**
 * What an empty list says. With a search it names the period, offers to search all time unless
 * it did, and to clear the search (LIST-6). Else it says that the month is empty, or that the
 * filters match nothing.
 *
 * Throws no exceptions.
 *
 * @param filter which expenses the list shows.
 * @param period what the period is called.
 * @param onClearFilters called when the user taps "Clear filters".
 * @param onClearSearch called when the user taps "Clear search".
 * @param onSearchAllTime called when the user taps "Search all time".
 */
@Composable
private fun Empty(
    filter: ExpenseFilter,
    period: String,
    onClearFilters: () -> Unit,
    onClearSearch: () -> Unit,
    onSearchAllTime: () -> Unit,
) {
    if (filter.search.isNotEmpty()) {
        val allTime = filter.period == ListPeriod.ALL_TIME
        Message(
            title = stringResource(R.string.list_none_title),
            text = stringResource(R.string.list_search_none_text, period, filter.search),
            button = if (allTime) null else stringResource(R.string.search_all_time),
            onClick = onSearchAllTime,
            link = stringResource(R.string.search_clear),
            onLink = onClearSearch,
        )
        return
    }
    val filtered = filter != ExpenseFilter()
    Message(
        title = stringResource(if (filtered) R.string.list_none_title else R.string.list_month_title),
        text = stringResource(if (filtered) R.string.list_none_text else R.string.list_month_text),
        button = if (filtered) stringResource(R.string.list_clear_filters) else null,
        onClick = onClearFilters,
    )
}

/**
 * The small text of the design, 13 sp.
 *
 * Throws no exceptions.
 *
 * @return the style.
 */
@Composable
private fun small(): TextStyle =
    MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 1.35.em)
