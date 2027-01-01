package io.github.rj_4.spendcairn.ui.analysis

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Comparison
import io.github.rj_4.spendcairn.data.ComparisonTotals
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.expense.label
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.theme.Hind
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal

/** Space between the columns of the table. */
private val ColumnGap = 6.dp

/**
 * One line of the table, as text. The amounts have no rupee sign, as in the design.
 *
 * @property name the category, or "Total".
 * @property was the amount of the month that is compared with.
 * @property now the amount of the chosen month.
 * @property change the change with its sign.
 * @property percentage the change in percent, or `null` if there is none to show.
 * @property said what TalkBack reads for the line.
 */
private data class Line(
    val name: String,
    val was: String,
    val now: String,
    val change: String,
    val percentage: String?,
    val said: String,
)

/**
 * The Compare tab, as `compare.png` in the design: the month, what it is compared with and the
 * view, the change of the total, and a table of the categories (ANA-3). The design does not draw
 * the choice of the month, which has a line of its own. All numbers are the server's. The bar stays
 * while the rest scrolls, unless large text makes it too high for that.
 *
 * Throws no exceptions.
 *
 * @param state the months and what the server answered for them.
 * @param view which of the two views to show (ANA-6).
 * @param scroll where the tab is scrolled to.
 * @param onChooseMonth called when the user taps the month.
 * @param onChooseWith called when the user taps what it is compared with.
 * @param onChooseView called when the user taps the view.
 * @param onRetry called to ask for the comparison again.
 */
@Composable
internal fun CompareScreen(
    state: CompareState,
    view: AnalysisView,
    scroll: ScrollState,
    onChooseMonth: () -> Unit,
    onChooseWith: () -> Unit,
    onChooseView: () -> Unit,
    onRetry: () -> Unit,
) {
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    val month = MONTH_AND_YEAR.format(state.shownMonth)
    val with = stringResource(
        R.string.compare_with,
        otherMonthText(state.shownWith, state.shownMonth),
    )
    val monthAction = stringResource(R.string.analysis_change_month)
    val withAction = stringResource(R.string.compare_change_with)
    val bar: @Composable () -> Unit = {
        AnalysisBar(
            first = with,
            onFirst = onChooseWith,
            firstAction = withAction,
            view = view,
            onView = onChooseView,
            stacked = largeText,
            above = month,
            onAbove = onChooseMonth,
            aboveAction = monthAction,
        )
    }
    Column(Modifier.fillMaxSize()) {
        if (!largeText) bar()
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
            if (largeText) bar()
            when (val content = state.content) {
                CompareContent.Loading -> Spinner(Modifier.fillMaxWidth().padding(top = 96.dp))
                is CompareContent.Failed -> LoadFailed(content.failure, onRetry)
                is CompareContent.Loaded -> Loaded(content.comparison, view)
            }
        }
    }
}

/**
 * The answer: the change of the total over the table, or only the month's total when there is
 * nothing earlier to compare with (ANA-5).
 *
 * Throws no exceptions.
 *
 * @param comparison the server's answer.
 * @param view which of its views to show.
 */
@Composable
private fun Loaded(comparison: Comparison, view: AnalysisView) {
    val totals = when (view) {
        AnalysisView.MY_EXPENSES -> comparison.myExpenses
        AnalysisView.TOTAL_PAID -> comparison.totalPaid
    }
    val colors = TaxiTheme.colors
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 12.dp)) {
        if (!comparison.hasEarlierData) {
            val days = spanText(comparison.from, comparison.to)
            val total = formatAmount(totals.total)
            Headline(days, total, null, stringResource(R.string.trend_said, days, total))
            Text(
                text = stringResource(R.string.compare_no_earlier_data),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.mute,
                modifier = Modifier.padding(top = 8.dp),
            )
            return@Column
        }
        Change(comparison, totals)
        // Expenses that were all paid for others add up to 0 in "My expenses".
        if (totals.categories.isEmpty()) {
            Text(
                text = stringResource(R.string.analysis_none_in_view),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.mute,
                modifier = Modifier.padding(top = 12.dp),
            )
        } else {
            Table(comparison, totals)
        }
    }
}

/**
 * How the total changed, `.cmpt` in the design: the days that are compared, the change, and the
 * percentage with both totals. There is no percentage when the other total is 0.
 *
 * Throws no exceptions.
 *
 * @param comparison the server's answer.
 * @param totals the view of it that is shown.
 */
@Composable
private fun Change(comparison: Comparison, totals: ComparisonTotals) {
    val spans = comparedSpans(
        comparison.from,
        comparison.to,
        comparison.withFrom,
        comparison.withTo,
    )
    val days = stringResource(R.string.compare_days, spans.first, spans.second)
    val was = formatAmount(totals.withTotal)
    val now = formatAmount(totals.total)
    val percentage = totals.percentage
    val detail = if (percentage == null) {
        stringResource(R.string.compare_from_to, was, now)
    } else {
        stringResource(R.string.compare_percentage_from_to, percentageText(percentage), was, now)
    }
    val words = changeWords(totals.change, percentage)
    Headline(
        caption = days,
        number = changeText(totals.change),
        detail = detail,
        said = stringResource(R.string.compare_said_total, days, words, was, now),
    )
}

/**
 * A large amount between a line that names it and, if there is one, a line that explains it. The
 * amount becomes smaller instead of breaking between its digits. TalkBack reads [said] for all of
 * it.
 *
 * Throws no exceptions.
 *
 * @param caption what the amount is of.
 * @param number the amount, with the rupee sign.
 * @param detail the line under it, or `null`.
 * @param said what TalkBack reads.
 */
@Composable
private fun Headline(caption: String, number: String, detail: String?, said: String) {
    val colors = TaxiTheme.colors
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = said }) {
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = colors.mute,
        )
        val rupee = number.indexOf('₹')
        val point = number.indexOf('.').let { if (it < 0) number.length else it }
        BasicText(
            // The rupee sign is always in Hind, and the paise are smaller.
            text = buildAnnotatedString {
                append(number.take(rupee))
                withStyle(SpanStyle(fontFamily = Hind)) { append('₹') }
                append(number.substring(rupee + 1, point))
                withStyle(SpanStyle(fontSize = 0.6.em)) { append(number.substring(point)) }
            },
            style = MaterialTheme.typography.titleLarge.copy(color = colors.ink, lineHeight = 1.25.em),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 16.sp,
                maxFontSize = 38.sp,
                stepSize = 1.sp,
            ),
        )
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.ink,
            )
        }
    }
}

/**
 * A change in words, for TalkBack, such as "up ₹675, 24.6%".
 *
 * Throws no exceptions.
 *
 * @param change the server's change.
 * @param percentage the server's percentage, or `null`.
 * @return the words.
 */
@Composable
private fun changeWords(change: BigDecimal, percentage: String?): String {
    if (change.signum() == 0) return stringResource(R.string.compare_said_same)
    val direction = if (change.signum() > 0) R.string.compare_said_up else R.string.compare_said_down
    val words = stringResource(direction, formatAmount(change.abs()))
    if (percentage == null) return words
    val share = stringResource(R.string.analysis_percentage, percentage.removePrefix("-"))
    return stringResource(R.string.trend_said, words, share)
}

/**
 * One line of the table.
 *
 * Throws no exceptions.
 *
 * @param name the category, or "Total".
 * @param months the names of the two columns: the other month's and the chosen one's.
 * @param was the amount of the other month.
 * @param now the amount of the chosen month.
 * @param change the server's change.
 * @param percentage the server's percentage, or `null`.
 * @return the line.
 */
@Composable
private fun line(
    name: String,
    months: Pair<String, String>,
    was: BigDecimal,
    now: BigDecimal,
    change: BigDecimal,
    percentage: String?,
): Line = Line(
    name = name,
    was = formatAmount(was).removePrefix("₹"),
    now = formatAmount(now).removePrefix("₹"),
    change = changeText(change).replace("₹", ""),
    // No change has no percentage to show, as in the design.
    percentage = percentage?.takeIf { change.signum() != 0 }?.let(::percentageText),
    said = stringResource(
        R.string.compare_said_line,
        name,
        months.first,
        formatAmount(was),
        months.second,
        formatAmount(now),
        changeWords(change, percentage),
    ),
)

/**
 * The table, `.cmp` in the design: each category with both amounts and the change, and the totals.
 * The amounts get the width they need. When that leaves too little for the names, such as with
 * large text or crores, each category's amounts go under its name, so that no amount or word
 * breaks.
 *
 * Throws no exceptions.
 *
 * @param comparison the server's answer.
 * @param totals the view of it that is shown.
 */
@Composable
private fun Table(comparison: Comparison, totals: ComparisonTotals) {
    val months = columnText(comparison.with, comparison.month) to
        columnText(comparison.month, comparison.with)
    val lines = totals.categories.map {
        line(
            stringResource(it.category.label),
            months,
            it.withAmount,
            it.amount,
            it.change,
            it.percentage,
        )
    }
    val total = line(
        stringResource(R.string.compare_total),
        months,
        totals.withTotal,
        totals.total,
        totals.change,
        totals.percentage,
    )
    val category = stringResource(R.string.compare_category)
    val changeTitle = stringResource(R.string.compare_change)
    val measurer = rememberTextMeasurer()
    val style = cellStyle()
    val bold = style.copy(fontWeight = FontWeight.SemiBold)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val all = lines + total
        val widths = with(LocalDensity.current) {
            // A pixel more, so that rounding to dp never breaks a text.
            fun widest(texts: List<String>): Dp =
                (texts.maxOf { measurer.measure(it, bold, softWrap = false).size.width } + 1).toDp()
            Triple(
                widest(all.map { it.was } + months.first),
                widest(all.map { it.now } + months.second),
                widest(all.map { it.change } + all.mapNotNull { it.percentage } + changeTitle),
            )
        }
        val word = with(LocalDensity.current) {
            (all.map { it.name } + category)
                .flatMap { it.split(' ') }
                .maxOf { measurer.measure(it, bold, softWrap = false).size.width }
                .toDp()
        }
        val room = maxWidth - widths.first - widths.second - widths.third - ColumnGap * 3
        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            if (room > word) {
                Columns(listOf(category, months.first, months.second, changeTitle), widths, lines, total)
            } else {
                Stacked(months, changeTitle, lines, total)
            }
        }
    }
}

/**
 * How a cell of the table is written.
 *
 * Throws no exceptions.
 *
 * @return the style.
 */
@Composable
private fun cellStyle(): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 1.25.em)

/**
 * The table with its four columns side by side. TalkBack skips the row of titles, because it reads
 * each line with its months.
 *
 * Throws no exceptions.
 *
 * @param titles the four titles.
 * @param widths the widths of the three columns of numbers.
 * @param lines the categories.
 * @param total the totals.
 */
@Composable
private fun Columns(
    titles: List<String>,
    widths: Triple<Dp, Dp, Dp>,
    lines: List<Line>,
    total: Line,
) {
    val colors = TaxiTheme.colors
    val style = cellStyle()
    Row(
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).clearAndSetSemantics {},
    ) {
        val title = style.copy(fontSize = 13.sp, color = colors.mute)
        Text(titles[0], Modifier.weight(1f), style = title)
        listOf(widths.first, widths.second, widths.third).forEachIndexed { index, width ->
            Text(titles[index + 1], Modifier.width(width), style = title, textAlign = TextAlign.End)
        }
    }
    HorizontalDivider(thickness = 2.dp, color = colors.rule)
    lines.forEach {
        ColumnsRow(it, widths, FontWeight.Normal)
        HorizontalDivider(color = colors.line)
    }
    HorizontalDivider(color = colors.rule)
    ColumnsRow(total, widths, FontWeight.SemiBold)
    DoubleRule()
}

/**
 * One line of the table with its numbers side by side. The change is bold, with the percentage
 * under it.
 *
 * Throws no exceptions.
 *
 * @param line what it says.
 * @param widths the widths of the three columns of numbers.
 * @param weight how bold the name and amounts are.
 */
@Composable
private fun ColumnsRow(line: Line, widths: Triple<Dp, Dp, Dp>, weight: FontWeight) {
    val colors = TaxiTheme.colors
    val style = cellStyle().copy(color = colors.ink, fontWeight = weight)
    Row(
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = line.said }
            .heightIn(min = 46.dp)
            .padding(vertical = 4.dp),
    ) {
        Text(line.name, Modifier.weight(1f), style = style)
        Text(line.was, Modifier.width(widths.first), style = style, textAlign = TextAlign.End)
        Text(line.now, Modifier.width(widths.second), style = style, textAlign = TextAlign.End)
        Column(Modifier.width(widths.third), horizontalAlignment = Alignment.End) {
            Text(line.change, style = style.copy(fontWeight = FontWeight.SemiBold))
            if (line.percentage != null) {
                Text(line.percentage, style = style.copy(fontSize = 12.sp, color = colors.mute))
            }
        }
    }
}

/**
 * The table for when its columns do not fit: each category's name over its amounts and change, each
 * with its title. A value goes under its title when both do not fit side by side.
 *
 * Throws no exceptions.
 *
 * @param months the titles of the two amounts.
 * @param changeTitle the title of the change.
 * @param lines the categories.
 * @param total the totals.
 */
@Composable
private fun Stacked(
    months: Pair<String, String>,
    changeTitle: String,
    lines: List<Line>,
    total: Line,
) {
    val colors = TaxiTheme.colors
    HorizontalDivider(thickness = 2.dp, color = colors.rule)
    (lines + total).forEachIndexed { index, line ->
        if (index == lines.size) HorizontalDivider(color = colors.rule)
        Column(
            Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = line.said }
                .padding(vertical = 8.dp),
        ) {
            Text(
                text = line.name,
                style = cellStyle().copy(color = colors.ink, fontWeight = FontWeight.SemiBold),
            )
            Value(months.first, line.was, FontWeight.Normal)
            Value(months.second, line.now, FontWeight.Normal)
            Value(changeTitle, line.change, FontWeight.SemiBold)
            if (line.percentage != null) {
                Text(
                    text = line.percentage,
                    style = cellStyle().copy(color = colors.mute),
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (index < lines.size) HorizontalDivider(color = colors.line)
    }
    DoubleRule()
}

/**
 * A title and its number, which goes on a line of its own when there is too little room.
 *
 * Throws no exceptions.
 *
 * @param title what the number is.
 * @param number the number.
 * @param weight how bold the number is.
 */
@Composable
private fun Value(title: String, number: String, weight: FontWeight) {
    val colors = TaxiTheme.colors
    FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(title, Modifier.padding(end = 12.dp), style = cellStyle().copy(color = colors.mute))
        Text(number, style = cellStyle().copy(color = colors.ink, fontWeight = weight))
    }
}

/**
 * The double line under the totals.
 *
 * Throws no exceptions.
 */
@Composable
private fun DoubleRule() {
    HorizontalDivider(color = TaxiTheme.colors.rule)
    Spacer(Modifier.height(2.dp))
    HorizontalDivider(color = TaxiTheme.colors.rule)
}
