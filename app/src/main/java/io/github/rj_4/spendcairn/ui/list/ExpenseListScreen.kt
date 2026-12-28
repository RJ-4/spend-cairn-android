package io.github.rj_4.spendcairn.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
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
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpenseTotals
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.CategoryBadge
import io.github.rj_4.spendcairn.ui.expense.label
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.Laila
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal
import java.time.LocalDate

/** From this text size on, things that stand side by side in the design go under each other. */
internal const val LARGE_TEXT = 1.3f

/** Below this height, the filters and totals scroll with the list, or little of it would be seen. */
private val LOW_SCREEN = 560.dp

/** The uneven round shapes of the avatar and the add button, as `.av` and `.plus` in the design. */
private val AvatarShape = RoundedCornerShape(19.dp, 16.dp, 20.dp, 15.dp)
private val AddShape = RoundedCornerShape(28.dp, 24.dp, 28.dp, 23.dp)

/**
 * The expense list, as `list.png` in the design, without the day totals, which the server does not
 * send, and without the tabs, whose screens do not exist yet.
 *
 * Throws no exceptions.
 *
 * @param state the filter, what the server answered for it and the date it was asked for.
 * @param initial letter of the user's avatar.
 * @param position where the list is scrolled to.
 * @param onFilter called when the user taps the period or the categories.
 * @param onClearFilters called when the user taps "Clear filters".
 * @param onRetry called to ask for the first page again.
 * @param onLoadMore called when the end of the loaded expenses comes into view.
 * @param onRetryMore called to ask for a next page again.
 * @param onAdd called when the user taps the add button.
 * @param onOpen called with the ID of the expense that the user taps.
 * @param onLogOut called when the user chooses "Log out".
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun ExpenseListScreen(
    state: ExpenseListState,
    initial: String,
    position: LazyListState,
    onFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryMore: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (id: String) -> Unit,
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    val content = state.content
    val top: @Composable () -> Unit = {
        FilterBar(state.filter, stacked = largeText, onFilter)
        Totals((content as? ListContent.Loaded)?.latest?.totals)
    }
    Column(
        modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
    ) {
        Header(initial, onLogOut)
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
                            Failed(content.failure, onRetry)
                        }
                        is ListContent.Loaded -> if (content.expenses.isEmpty()) {
                            item(key = "empty") { Empty(state.filter, onClearFilters) }
                        } else {
                            days(content.expenses, state.today, largeText, onOpen)
                            if (content.latest.nextCursor != null) {
                                item(key = "more") { More(content, onLoadMore, onRetryMore) }
                            }
                        }
                    }
                }
            }
        }
        AddBar(onAdd)
    }
}

/**
 * The title of the screen, and the avatar with its menu.
 *
 * Throws no exceptions.
 *
 * @param initial letter of the avatar.
 * @param onLogOut called when the user chooses "Log out".
 */
@Composable
private fun Header(initial: String, onLogOut: () -> Unit) {
    val colors = TaxiTheme.colors
    var open by remember { mutableStateOf(false) }
    val menu = stringResource(R.string.list_account_menu)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 6.dp),
    ) {
        Text(
            text = stringResource(R.string.list_title),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 1.2.em),
            color = colors.ink,
            modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
        )
        Box(Modifier.padding(end = 6.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClickLabel = menu, role = Role.Button) { open = true }
                    .semantics { contentDescription = menu },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(36.dp).background(colors.act, AvatarShape),
                ) {
                    // A picture of a letter: it keeps the size of its circle.
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = with(LocalDensity.current) { 15.dp.toSp() },
                            lineHeight = 1.em,
                        ),
                        color = colors.on,
                    )
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.log_out)) },
                    onClick = {
                        open = false
                        onLogOut()
                    },
                )
            }
        }
    }
}

/**
 * The period and the categories of the list. Tapping either opens the filter screen.
 *
 * Throws no exceptions.
 *
 * @param filter which expenses the list shows.
 * @param stacked whether the two go under each other, so that large text breaks no word.
 * @param onFilter called when the user taps one.
 */
@Composable
private fun FilterBar(filter: ExpenseFilter, stacked: Boolean, onFilter: () -> Unit) {
    val line = TaxiTheme.colors.line
    val period = if (filter.period == ListPeriod.CUSTOM) {
        // ExpenseFilter refuses a custom period without both dates.
        datesText(filter.from!!, filter.to!!)
    } else {
        stringResource(filter.period.label)
    }
    val categories = when (filter.categories.size) {
        0 -> stringResource(R.string.list_all_categories)
        1 -> stringResource(filter.categories.single().label)
        else -> pluralStringResource(
            R.plurals.list_categories,
            filter.categories.size,
            filter.categories.size,
        )
    }
    // The line colour shows through the gaps.
    val bar = Modifier.fillMaxWidth().background(line).padding(vertical = 1.dp)
    val gaps = Arrangement.spacedBy(1.dp)
    if (stacked) {
        Column(bar, verticalArrangement = gaps) {
            FilterButton(period, onFilter, Modifier.fillMaxWidth())
            FilterButton(categories, onFilter, Modifier.fillMaxWidth())
        }
    } else {
        Row(bar.height(IntrinsicSize.Min), horizontalArrangement = gaps) {
            FilterButton(period, onFilter, Modifier.weight(1f).fillMaxHeight())
            FilterButton(categories, onFilter, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/**
 * One half of the filter bar.
 *
 * Throws no exceptions.
 *
 * @param text what is chosen.
 * @param onClick called when the user taps it.
 * @param modifier changes the size or place of the button.
 */
@Composable
private fun FilterButton(text: String, onClick: () -> Unit, modifier: Modifier) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .background(colors.soft)
            .clickable(
                onClickLabel = stringResource(R.string.list_change_filters),
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .padding(start = 18.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ink,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(R.drawable.ic_down),
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(18.dp),
        )
    }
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
 * Adds a heading for each day and its expenses to the list. The server sends them newest first.
 *
 * Throws no exceptions.
 *
 * @param expenses the loaded expenses.
 * @param today the current date in India.
 * @param largeText whether the amounts go under the description.
 * @param onOpen called with the ID of the expense that the user taps.
 */
private fun LazyListScope.days(
    expenses: List<Expense>,
    today: LocalDate,
    largeText: Boolean,
    onOpen: (id: String) -> Unit,
) {
    expenses.groupBy { it.date }.forEach { (date, ofDay) ->
        item(key = date.toString()) { DayHeading(date, today) }
        itemsIndexed(ofDay, key = { _, expense -> expense.id }) { index, expense ->
            if (index > 0) {
                HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = TaxiTheme.colors.line)
            }
            ExpenseRow(expense, largeText, onOpen)
        }
    }
}

/**
 * The heading of a day. TalkBack reads it as a heading, so a user can jump from day to day.
 *
 * Throws no exceptions.
 *
 * @param date the day.
 * @param today the current date in India.
 */
@Composable
private fun DayHeading(date: LocalDate, today: LocalDate) {
    val colors = TaxiTheme.colors
    val weekday = weekdayText(date)
    Row(
        verticalAlignment = Alignment.CenterVertically,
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
            modifier = Modifier.widthIn(min = 38.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = monthText(date, today),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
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
 */
@Composable
private fun ExpenseRow(expense: Expense, largeText: Boolean, onOpen: (id: String) -> Unit) {
    val colors = TaxiTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.list_open),
                role = Role.Button,
            ) { onOpen(expense.id) }
            .padding(horizontal = 18.dp)
            .heightIn(min = 56.dp)
            .padding(top = 9.dp, bottom = 7.dp),
    ) {
        CategoryBadge(expense.category)
        Column(Modifier.weight(1f)) {
            Text(
                text = expense.description,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 1.25.em),
                color = colors.ink,
            )
            Text(
                text = stringResource(
                    R.string.list_category_and_mode,
                    stringResource(expense.category.label),
                    stringResource(expense.paymentMode.label),
                ),
                style = small(),
                color = colors.mute,
            )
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
private fun More(list: ListContent.Loaded, onLoadMore: () -> Unit, onRetryMore: () -> Unit) {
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
 * The sign that the app is waiting.
 *
 * Throws no exceptions.
 *
 * @param modifier changes the size or place of the box around it.
 */
@Composable
private fun Spinner(modifier: Modifier) {
    val loading = stringResource(R.string.loading)
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            color = TaxiTheme.colors.act,
            modifier = Modifier.semantics {
                contentDescription = loading
                liveRegion = LiveRegionMode.Polite
            },
        )
    }
}

/**
 * Says why the list could not be loaded, and offers Retry (APP-3).
 *
 * Throws no exceptions.
 *
 * @param failure why it could not.
 * @param onRetry called when the user taps "Retry".
 */
@Composable
private fun Failed(failure: ApiFailure, onRetry: () -> Unit) {
    val (title, text) = when (failure) {
        ApiFailure.NoConnection -> R.string.no_connection_title to R.string.no_connection_text
        is ApiFailure.RateLimited -> R.string.rate_limited_title to R.string.rate_limited_text
        else -> R.string.unavailable_title to R.string.unavailable_text
    }
    Message(
        title = stringResource(title),
        text = stringResource(text),
        button = stringResource(R.string.retry),
        onClick = onRetry,
    )
}

/**
 * Says that nothing matches. With another filter than the one the screen opens with, it offers to
 * clear the filters.
 *
 * Throws no exceptions.
 *
 * @param filter which expenses the list shows.
 * @param onClearFilters called when the user taps "Clear filters".
 */
@Composable
private fun Empty(filter: ExpenseFilter, onClearFilters: () -> Unit) {
    val filtered = filter != ExpenseFilter()
    Message(
        title = stringResource(if (filtered) R.string.list_none_title else R.string.list_month_title),
        text = stringResource(if (filtered) R.string.list_none_text else R.string.list_month_text),
        button = if (filtered) stringResource(R.string.list_clear_filters) else null,
        onClick = onClearFilters,
    )
}

/**
 * A short message in place of the expenses. TalkBack reads its heading when it appears.
 *
 * Throws no exceptions.
 *
 * @param title the heading.
 * @param text the words under it.
 * @param button text of the button, or `null` for none.
 * @param onClick called when the user taps the button.
 */
@Composable
private fun Message(title: String, text: String, button: String?, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(top = 64.dp, bottom = 16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, lineHeight = 1.25.em),
            color = TaxiTheme.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 18.dp)
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = TaxiTheme.colors.mute,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp),
        )
        if (button != null) FootButton(button, onClick)
    }
}

/**
 * The bar with the add button, at the place that the design gives it among the tabs.
 *
 * Throws no exceptions.
 *
 * @param onAdd called when the user taps the button.
 */
@Composable
private fun AddBar(onAdd: () -> Unit) {
    val colors = TaxiTheme.colors
    val add = stringResource(R.string.add_expense)
    Column(Modifier.fillMaxWidth().background(colors.sf)) {
        HorizontalDivider(color = colors.line)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().height(67.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(62.dp, 52.dp)
                    .clip(AddShape)
                    .background(colors.acc)
                    .clickable(role = Role.Button, onClick = onAdd)
                    .semantics { contentDescription = add },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_plus),
                    contentDescription = null,
                    tint = colors.onacc,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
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
