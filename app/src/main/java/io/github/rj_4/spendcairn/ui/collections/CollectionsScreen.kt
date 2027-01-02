package io.github.rj_4.spendcairn.ui.collections

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.CollectionFilter
import io.github.rj_4.spendcairn.data.CollectionPeriod
import io.github.rj_4.spendcairn.data.CollectionRow
import io.github.rj_4.spendcairn.data.CollectionSection
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.Choice
import io.github.rj_4.spendcairn.ui.expense.ChoiceSheet
import io.github.rj_4.spendcairn.ui.expense.ExpensesTab
import io.github.rj_4.spendcairn.ui.expense.ExpensesTitle
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.Message
import io.github.rj_4.spendcairn.ui.expense.PeriodBar
import io.github.rj_4.spendcairn.ui.expense.PeriodKind
import io.github.rj_4.spendcairn.ui.expense.SearchBox
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.expense.highlighted
import io.github.rj_4.spendcairn.ui.expense.periodTitle
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.list.label
import io.github.rj_4.spendcairn.ui.session.stonePath
import io.github.rj_4.spendcairn.ui.theme.Laila
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** The kind of the panel of periods that a period of the collections is. */
internal val CollectionPeriod.kind: PeriodKind
    get() = when (this) {
        CollectionPeriod.CURRENT_YEAR -> PeriodKind.YEAR
        CollectionPeriod.CUSTOM -> PeriodKind.CUSTOM
        CollectionPeriod.ALL_TIME -> PeriodKind.ALL_TIME
    }

/**
 * The list of collections, the second tab of the Expenses page (COL-4 to COL-9).
 *
 * Throws no exceptions.
 *
 * @param state the period, order and search, what the server answered and the date it was asked for.
 * @param initial letter of the user's avatar.
 * @param position where the list is scrolled to.
 * @param onShowExpenses called when the user taps the Expenses tab.
 * @param onEarlier called when the user taps the arrow back.
 * @param onLater called when the user taps the arrow forward.
 * @param onChoosePeriod called when the user taps the period.
 * @param onSort called with the order that the user chooses.
 * @param onOpenSearch called when the user taps the search icon.
 * @param onCloseSearch called when the user closes the search box.
 * @param onType called with the new text of the search box.
 * @param onSearch called for the keyboard's Search key.
 * @param onClearSearch called when the user taps "Clear search" under an empty list.
 * @param onAllTime called when the user asks for all time.
 * @param onRetry called to ask for the list again.
 * @param onOpen called with the ID of the collection that the user taps.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the list. It is left out while the keyboard is open.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun CollectionsScreen(
    state: CollectionsState,
    initial: String,
    position: LazyListState,
    onShowExpenses: () -> Unit,
    onEarlier: () -> Unit,
    onLater: () -> Unit,
    onChoosePeriod: () -> Unit,
    onSort: (ExpenseSort) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onType: (String) -> Unit,
    onSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onAllTime: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (id: String) -> Unit,
    onProfile: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    val content = state.content
    // As in the expense list: the screen makes room for the keyboard, and hides the bar then.
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val focus = LocalFocusManager.current
    // Only a box that the user just opened takes the cursor, not one that comes back.
    var opening by remember { mutableStateOf(false) }
    val filter = state.filter
    val answer = (content as? CollectionsContent.Loaded)?.list
    val period = periodTitle(
        filter.period.kind,
        filter.back,
        answer?.from ?: filter.from,
        answer?.to ?: filter.to,
    )
    Column(
        modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .imePadding(),
    ) {
        if (state.searching) {
            SearchBox(
                text = state.typed,
                hint = stringResource(R.string.collections_search_hint),
                takeFocus = opening,
                onType = onType,
                onSearch = onSearch,
                onClose = {
                    opening = false
                    onCloseSearch()
                },
            )
        } else {
            ExpensesTitle(
                shown = ExpensesTab.COLLECTIONS,
                onShow = { onShowExpenses() },
                searchName = stringResource(R.string.collections_search_hint),
                onSearch = {
                    opening = true
                    onOpenSearch()
                },
                initial = initial,
                onProfile = onProfile,
            )
        }
        PeriodBar(
            title = period,
            arrows = filter.period.kind.hasArrows,
            laterEnabled = filter.back > 0,
            onEarlier = onEarlier,
            onLater = onLater,
            onChoose = {
                // A search box that kept the cursor would bring the keyboard back.
                focus.clearFocus()
                onChoosePeriod()
            },
            end = { SortCell(state.sort, onSort) },
        )
        LazyColumn(state = position, modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (content) {
                CollectionsContent.Loading -> item(key = "loading") {
                    Spinner(Modifier.fillParentMaxWidth().padding(top = 96.dp))
                }
                is CollectionsContent.Failed -> item(key = "failed") {
                    LoadFailed(content.failure, onRetry)
                }
                is CollectionsContent.Loaded -> if (content.list.count == 0) {
                    item(key = "empty") { Empty(filter, period, onAllTime, onClearSearch) }
                } else {
                    if (filter.search.isNotEmpty()) {
                        item(key = "matches") { Matches(content.list.count) }
                    }
                    sections(content.list.sections, content.list.sectioned, state, period, largeText, onOpen)
                }
            }
        }
        if (!keyboardOpen) bottomBar()
    }
}

/**
 * The square button of the order, at the end of the period bar. It is filled when the order is not
 * Newest first, and TalkBack says the current order. It opens the panel of the orders (COL-8).
 *
 * Throws no exceptions.
 *
 * @param current the order of the list.
 * @param onSort called with the order that the user chooses.
 */
@Composable
private fun SortCell(current: ExpenseSort, onSort: (ExpenseSort) -> Unit) {
    val colors = TaxiTheme.colors
    val focus = LocalFocusManager.current
    var open by rememberSaveable { mutableStateOf(false) }
    val said = stringResource(R.string.sort_button, stringResource(current.label))
    val filled = current != ExpenseSort.NEWEST
    VerticalDivider(Modifier.heightIn(max = 48.dp), color = colors.line)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(50.dp)
            .heightIn(min = 48.dp)
            .background(if (filled) colors.dg else colors.soft)
            .clickable(role = Role.Button) {
                focus.clearFocus()
                open = true
            }
            .semantics { contentDescription = said },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_sort),
            contentDescription = null,
            tint = if (filled) colors.ondg else colors.ink,
            modifier = Modifier.size(20.dp),
        )
    }
    if (open) {
        ChoiceSheet(stringResource(R.string.collections_sort_title), { open = false }) {
            ExpenseSort.entries.forEach { sort ->
                Choice(stringResource(sort.label), sort == current) {
                    open = false
                    onSort(sort)
                }
            }
        }
    }
}

/**
 * How many collections a search found (COL-9). TalkBack reads it when it changes.
 *
 * Throws no exceptions.
 *
 * @param count the server's number.
 */
@Composable
private fun Matches(count: Int) {
    Text(
        text = pluralStringResource(R.plurals.collections_match, count, count),
        style = MaterialTheme.typography.bodyMedium,
        color = TaxiTheme.colors.mute,
        modifier = Modifier
            .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * Adds the sections and their rows to the list, as the server ordered them. Only a list that is
 * separated by year has headings, and the section of the empty collections has none.
 *
 * Throws no exceptions.
 *
 * @param sections the server's sections.
 * @param sectioned whether they are years.
 * @param state for the current date.
 * @param period what the period is called, for the part of a collection that lies in it.
 * @param largeText whether the amounts go under the name.
 * @param onOpen called with the ID of the collection that the user taps.
 */
private fun LazyListScope.sections(
    sections: List<CollectionSection>,
    sectioned: Boolean,
    state: CollectionsState,
    period: String,
    largeText: Boolean,
    onOpen: (id: String) -> Unit,
) {
    sections.forEach { section ->
        val year = section.year
        if (sectioned && year != null) {
            item(key = "year$year") { YearHeading(year, section.collections.size) }
        }
        items(section.collections, key = { it.id }) {
            Line(it, year ?: state.today.year, period, largeText, onOpen, state.filter.search)
            HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = TaxiTheme.colors.line)
        }
    }
}

/**
 * The heading of a year, with how many collections it has. TalkBack reads both as one heading.
 *
 * Throws no exceptions.
 *
 * @param year the year.
 * @param count how many rows are under it.
 */
@Composable
private fun YearHeading(year: Int, count: Int) {
    val colors = TaxiTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.soft)
            .padding(horizontal = 18.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        Text(
            text = year.toString(),
            style = TextStyle(
                fontFamily = Laila,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineHeight = 1.2.em,
            ),
            color = colors.ink,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = pluralStringResource(R.plurals.collections_count, count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mute,
        )
    }
}

/**
 * One collection: its name, the days and number of its expenses, and what it adds up to. TalkBack
 * reads the row as one button.
 *
 * Throws no exceptions.
 *
 * @param collection the server's row.
 * @param usualYear the year that its dates leave out.
 * @param period what the period is called.
 * @param largeText whether the amounts go under the name.
 * @param onOpen called with its ID when the user taps it.
 * @param search what was searched for, whose words are marked in the name.
 */
@Composable
private fun Line(
    collection: CollectionRow,
    usualYear: Int,
    period: String,
    largeText: Boolean,
    onOpen: (id: String) -> Unit,
    search: String,
) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.collections_open),
                role = Role.Button,
            ) { onOpen(collection.id) }
            .padding(horizontal = 18.dp)
            .heightIn(min = 66.dp)
            .padding(top = 9.dp, bottom = 7.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = highlighted(collection.name, search, colors.gr),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ink,
            )
            val first = collection.firstDate
            val last = collection.lastDate
            Text(
                text = if (first == null || last == null) {
                    stringResource(R.string.collections_empty_row)
                } else {
                    stringResource(
                        R.string.collections_about,
                        collectionDates(first, last, usualYear),
                        pluralStringResource(
                            R.plurals.collections_expenses,
                            collection.expenseCount,
                            collection.expenseCount,
                        ),
                    )
                },
                style = small(),
                color = colors.mute,
            )
            if (largeText) Amounts(collection, period, Alignment.Start)
        }
        if (!largeText) Amounts(collection, period, Alignment.End)
        Icon(
            painter = painterResource(R.drawable.ic_next),
            contentDescription = null,
            tint = colors.mute,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * What a collection adds up to, and below it the part of it in the period (COL-6). An empty one has
 * no amount.
 *
 * Throws no exceptions.
 *
 * @param collection the server's row.
 * @param period what the period is called.
 * @param alignment side that the texts line up on.
 */
@Composable
private fun Amounts(collection: CollectionRow, period: String, alignment: Alignment.Horizontal) {
    if (collection.expenseCount == 0) return
    Column(horizontalAlignment = alignment) {
        Text(
            text = formatAmount(collection.myExpenseAmount),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = TaxiTheme.colors.ink,
        )
        val part = collection.periodMyExpenseAmount ?: return@Column
        Text(
            text = stringResource(R.string.collections_part, formatAmount(part), period),
            style = small(),
            color = TaxiTheme.colors.mute,
            textAlign = if (alignment == Alignment.End) TextAlign.End else TextAlign.Start,
            // Long custom dates wrap and leave the name its room. An amount has no spaces to wrap at.
            modifier = Modifier.widthIn(max = 160.dp),
        )
    }
}

/**
 * What an empty list says: that nothing matches the search, that the user has no collections, or
 * that none has an expense in the period.
 *
 * Throws no exceptions.
 *
 * @param filter which collections the list shows.
 * @param period what the period is called.
 * @param onAllTime called when the user asks for all time.
 * @param onClearSearch called when the user taps "Clear search".
 */
@Composable
private fun Empty(
    filter: CollectionFilter,
    period: String,
    onAllTime: () -> Unit,
    onClearSearch: () -> Unit,
) {
    val allTime = filter.period == CollectionPeriod.ALL_TIME
    when {
        filter.search.isNotEmpty() -> Message(
            title = stringResource(R.string.collections_none_found_title),
            text = if (allTime) {
                stringResource(R.string.collections_no_name_matches, filter.search)
            } else {
                stringResource(R.string.list_search_none_text, period, filter.search)
            },
            button = if (allTime) null else stringResource(R.string.search_all_time),
            onClick = onAllTime,
            link = stringResource(R.string.search_clear),
            onLink = onClearSearch,
        )
        allTime -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            OneStone()
            Message(
                title = stringResource(R.string.collections_none_title),
                text = stringResource(R.string.collections_none_text),
                button = null,
                onClick = {},
                top = 24.dp,
            )
        }
        else -> Message(
            title = stringResource(R.string.collections_none_found_title),
            text = stringResource(R.string.collections_none_in_period, period),
            button = stringResource(R.string.collections_show_all_time),
            onClick = onAllTime,
        )
    }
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

/**
 * One stone on the ground, above the text of a user without collections, as in the design.
 * Decoration only, so TalkBack skips it.
 *
 * Throws no exceptions.
 */
@Composable
private fun OneStone() {
    val colors = TaxiTheme.colors
    Canvas(Modifier.padding(top = 112.dp).size(100.dp, 27.dp)) {
        drawPath(stonePath(size.width, size.height, seed = 4), colors.s3)
    }
    Box(Modifier.fillMaxWidth().height(14.dp).background(colors.gr))
}
