package io.github.rj_4.spendcairn.ui.analysis

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Trend
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.DAY_AND_MONTH
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/** Corners of a day. */
private val DayShape = RoundedCornerShape(3.dp)

/** The right end of a month's bar. Its left end is square, as in the design. */
private val BarShape = RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp)

/** Space between the days of the calendar. */
private val DayGap = 2.dp

/** The shortest line that a bar beside its month and amount can be read on. */
private val ShortestBar = 72.dp

/** Space between a month, its bar and its amount. */
private val MonthGap = 8.dp

/** What one day or month shows in a view. */
private data class Spent<T>(val of: T, val amount: BigDecimal)

/**
 * The Trend tab, as `trend.png` in the design: the month and the view, a calendar of the month's
 * days, and a bar for each month of its year (ANA-2). All totals are the server's. The bar at the
 * top stays while the rest scrolls, unless large text makes it too high for that.
 *
 * Throws no exceptions.
 *
 * @param state the month and what the server answered for it.
 * @param view which of the two amounts to show (ANA-6).
 * @param scroll where the tab is scrolled to.
 * @param onChooseMonth called when the user taps the month.
 * @param onChooseView called when the user taps the view.
 * @param onRetry called to ask for the trend again.
 */
@Composable
internal fun TrendScreen(
    state: TrendState,
    view: AnalysisView,
    scroll: ScrollState,
    onChooseMonth: () -> Unit,
    onChooseView: () -> Unit,
    onRetry: () -> Unit,
) {
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    val month = MONTH_AND_YEAR.format(state.shownMonth)
    val monthAction = stringResource(R.string.analysis_change_month)
    val bar: @Composable () -> Unit = {
        AnalysisBar(month, onChooseMonth, monthAction, view, onChooseView, stacked = largeText)
    }
    Column(Modifier.fillMaxSize()) {
        if (!largeText) bar()
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
            if (largeText) bar()
            when (val content = state.content) {
                TrendContent.Loading -> Spinner(Modifier.fillMaxWidth().padding(top = 96.dp))
                is TrendContent.Failed -> LoadFailed(content.failure, onRetry)
                is TrendContent.Loaded -> Loaded(content.trend, view, state.runningDate)
            }
        }
    }
}

/**
 * The answer: the days of the month under their total, and the months of the year under theirs.
 *
 * Throws no exceptions.
 *
 * @param trend the server's answer.
 * @param view which of its amounts to show.
 * @param today the day that the month that is not over runs to.
 */
@Composable
private fun Loaded(trend: Trend, view: AnalysisView, today: LocalDate) {
    val mine = view == AnalysisView.MY_EXPENSES
    val days = trend.days.map {
        Spent(it.date, if (mine) it.myExpenseAmount else it.totalPaidAmount)
    }
    val months = trend.months.map {
        Spent(it.month, if (mine) it.myExpenseAmount else it.totalPaidAmount)
    }
    val dayTotal = with(trend.dayTotals) { if (mine) myExpenseAmount else totalPaidAmount }
    val yearTotal = with(trend.yearTotals) { if (mine) myExpenseAmount else totalPaidAmount }
    val current = YearMonth.from(today)
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 10.dp)) {
        Total(
            stringResource(R.string.trend_days_title, MONTH_NAME.format(trend.month)),
            dayTotal,
        )
        Days(trend.month, days)
        Spacer(Modifier.height(10.dp))
        Total(stringResource(R.string.trend_months_title, trend.month.year.toString()), yearTotal)
        HorizontalDivider(thickness = 2.dp, color = TaxiTheme.colors.rule)
        Months(months, current)
        if (months.any { it.of == current }) {
            Text(
                text = stringResource(
                    R.string.trend_runs_to_today,
                    MONTH_NAME.format(current),
                    DAY_AND_MONTH.format(today),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = TaxiTheme.colors.mute,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

/**
 * The days of the month: a calendar, or a list when the calendar's places are too narrow for the
 * amounts, such as with large text, so that no amount breaks.
 *
 * Throws no exceptions.
 *
 * @param month the month.
 * @param days its days up to today, each with its amount.
 */
@Composable
private fun Days(month: YearMonth, days: List<Spent<LocalDate>>) {
    val measurer = rememberTextMeasurer()
    val style = dayAmountStyle()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val place = with(LocalDensity.current) { ((maxWidth - DayGap * 6) / 7).roundToPx() }
        // The day's number and the weekday are shorter than the widest of these.
        val widest = (days.map { shortAmount(it.amount) } + "30")
            .maxOf { measurer.measure(it, style, softWrap = false).size.width }
        if (widest < place) Calendar(month, days) else DayList(days)
    }
}

/**
 * How the amount of a day is written.
 *
 * Throws no exceptions.
 *
 * @return the style.
 */
@Composable
private fun dayAmountStyle(): TextStyle = MaterialTheme.typography.bodyMedium.copy(
    fontSize = 13.sp,
    lineHeight = 1.2.em,
    fontWeight = FontWeight.SemiBold,
)

/**
 * The shade of a day and what is written on it.
 *
 * Throws no exceptions.
 *
 * @param amount what was spent that day.
 * @return the background and the colour of its text.
 */
@Composable
private fun shade(amount: BigDecimal): Pair<Color, Color> {
    val colors = TaxiTheme.colors
    return when (shadeStep(amount)) {
        0 -> colors.bg to colors.ink
        1 -> colors.h1 to colors.ink
        2 -> colors.h2 to colors.ink
        3 -> colors.h3 to colors.t3
        else -> colors.h4 to colors.t4
    }
}

/**
 * The calendar, `.cal` in the design, with weeks from Monday. Days after today are grey numbers
 * without an amount. TalkBack reads each day with its weekday and exact amount, so it skips the
 * row of weekday letters.
 *
 * Throws no exceptions.
 *
 * @param month the month.
 * @param days its days up to today, each with its amount.
 */
@Composable
private fun Calendar(month: YearMonth, days: List<Spent<LocalDate>>) {
    val amounts = days.associate { it.of.dayOfMonth to it.amount }
    val places: List<Int?> =
        List<Int?>(daysBefore(month)) { null } + (1..month.lengthOfMonth()).toList()
    Column(verticalArrangement = Arrangement.spacedBy(DayGap)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(DayGap),
            modifier = Modifier.clearAndSetSemantics {},
        ) {
            "MTWTFSS".forEach {
                Text(
                    text = it.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = TaxiTheme.colors.mute,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        places.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(DayGap)) {
                for (column in 0 until 7) {
                    val day = week.getOrNull(column)
                    val place = Modifier.weight(1f)
                    if (day == null) {
                        Spacer(place)
                    } else {
                        Day(month.atDay(day), amounts[day], place)
                    }
                }
            }
        }
    }
}

/**
 * One day of the calendar.
 *
 * Throws no exceptions.
 *
 * @param date the day.
 * @param amount what was spent, or `null` for a day that is still to come.
 * @param modifier gives it its place.
 */
@Composable
private fun Day(date: LocalDate, amount: BigDecimal?, modifier: Modifier) {
    val colors = TaxiTheme.colors
    val said = if (amount == null) {
        stringResource(R.string.trend_said_to_come, SAID_DAY.format(date))
    } else {
        stringResource(R.string.trend_said, SAID_DAY.format(date), formatAmount(amount))
    }
    val (background, ink) = if (amount == null) colors.bg to colors.mute else shade(amount)
    // A day without expenses has an outline instead of a shade.
    val outline = if (amount != null && amount.signum() == 0) {
        Modifier.border(1.dp, colors.line, DayShape)
    } else {
        Modifier
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(DayShape)
            .background(background)
            .then(outline)
            .clearAndSetSemantics { contentDescription = said }
            .heightIn(min = if (amount == null) 26.dp else 43.dp)
            .padding(top = 5.dp, bottom = 3.dp),
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 1.2.em),
            color = ink,
            maxLines = 1,
            softWrap = false,
        )
        if (amount != null) {
            Text(
                text = shortAmount(amount),
                style = dayAmountStyle(),
                color = ink,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * The days up to today one under another, each with its shade and exact amount. The amount goes
 * under a day that leaves too little room.
 *
 * Throws no exceptions.
 *
 * @param days the days, each with its amount.
 */
@Composable
private fun DayList(days: List<Spent<LocalDate>>) {
    val colors = TaxiTheme.colors
    Column(Modifier.fillMaxWidth()) {
        days.forEachIndexed { index, day ->
            if (index > 0) HorizontalDivider(color = colors.line)
            val said = stringResource(
                R.string.trend_said,
                SAID_DAY.format(day.of),
                formatAmount(day.amount),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = said }
                    .padding(vertical = 4.dp),
            ) {
                Box(
                    Modifier
                        .width(12.dp)
                        .height(24.dp)
                        .clip(DayShape)
                        .background(shade(day.amount).first)
                        .border(1.dp, colors.line, DayShape),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = LISTED_DAY.format(day.of),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mute,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                    Text(
                        text = formatAmount(day.amount),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.ink,
                    )
                }
            }
        }
    }
}

/**
 * The months of the year, `.yr` in the design: each with a bar and its amount. The month that is
 * not over has a striped bar. The bar goes under its month and amount when there is too little
 * room beside them.
 *
 * Throws no exceptions.
 *
 * @param months the months, each with its amount.
 * @param current the month of today.
 */
@Composable
private fun Months(months: List<Spent<YearMonth>>, current: YearMonth) {
    val largest = months.maxOfOrNull { it.amount } ?: BigDecimal.ZERO
    val measurer = rememberTextMeasurer()
    val nameStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 1.3.em)
    val amountStyle = nameStyle.copy(fontWeight = FontWeight.SemiBold)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Every bar is drawn on a line of the same length, so that they can be compared.
        val (nameWidth, amountWidth) = with(LocalDensity.current) {
            val name = months.maxOfOrNull {
                measurer.measure(SHORT_MONTH.format(it.of), nameStyle).size.width
            } ?: 0
            val amount = months.maxOfOrNull {
                measurer.measure(formatAmount(it.amount), amountStyle).size.width
            } ?: 0
            // A pixel more, so that rounding to dp never breaks a text.
            (name + 1).toDp() to (amount + 1).toDp()
        }
        val stacked = maxWidth - nameWidth - amountWidth - MonthGap * 2 < ShortestBar
        Column(Modifier.fillMaxWidth()) {
            months.forEach {
                MonthRow(
                    month = it,
                    part = monthPart(it.amount, largest),
                    running = it.of == current,
                    nameWidth = nameWidth,
                    amountWidth = amountWidth,
                    stacked = stacked,
                )
                HorizontalDivider(color = TaxiTheme.colors.line)
            }
        }
    }
}

/**
 * One month. TalkBack reads its name and exact amount, and that it is not over.
 *
 * Throws no exceptions.
 *
 * @param month the month and its amount.
 * @param part how long its bar is, from 0 to 1.
 * @param running whether the month is not over.
 * @param nameWidth room for the longest month name.
 * @param amountWidth room for the longest amount.
 * @param stacked whether the bar goes under the name and amount.
 */
@Composable
private fun MonthRow(
    month: Spent<YearMonth>,
    part: Float,
    running: Boolean,
    nameWidth: Dp,
    amountWidth: Dp,
    stacked: Boolean,
) {
    val colors = TaxiTheme.colors
    val style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 1.3.em)
    val said = stringResource(
        if (running) R.string.trend_said_running else R.string.trend_said,
        MONTH_AND_YEAR.format(month.of),
        formatAmount(month.amount),
    )
    val name: @Composable (Modifier) -> Unit = {
        Text(SHORT_MONTH.format(month.of), it, color = colors.mute, style = style)
    }
    val amount: @Composable (Modifier) -> Unit = {
        Text(
            text = formatAmount(month.amount),
            style = style.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ink,
            textAlign = TextAlign.End,
            modifier = it,
        )
    }
    val bar: @Composable (Modifier) -> Unit = { place ->
        Box(place) { Bar(part, running) }
    }
    val row = Modifier
        .fillMaxWidth()
        .clearAndSetSemantics { contentDescription = said }
        .heightIn(min = 28.dp)
        .padding(vertical = 3.dp)
    if (stacked) {
        Column(row) {
            FlowRow(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                name(Modifier.padding(end = MonthGap))
                amount(Modifier)
            }
            bar(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            row,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MonthGap),
        ) {
            name(Modifier.width(nameWidth))
            bar(Modifier.weight(1f))
            amount(Modifier.width(amountWidth))
        }
    }
}

/**
 * A month's bar. The one of a month that is not over is striped with an outline, so that it
 * differs by more than its colour (UX-2).
 *
 * Throws no exceptions.
 *
 * @param part how much of the line it fills, from 0 to 1.
 * @param striped whether the month is not over.
 */
@Composable
private fun Bar(part: Float, striped: Boolean) {
    val color = TaxiTheme.colors.act
    val bar = Modifier.fillMaxWidth(part).height(11.dp).clip(BarShape)
    if (!striped) {
        Box(bar.background(color))
        return
    }
    Box(
        bar.drawBehind {
            // Stripes 3 dp wide and 3 dp apart, at 45 degrees.
            val step = 6.dp.toPx() * 1.4142f
            var x = -size.height
            while (x < size.width) {
                drawLine(
                    color = color,
                    start = Offset(x, size.height),
                    end = Offset(x + size.height, 0f),
                    strokeWidth = 3.dp.toPx(),
                )
                x += step
            }
            // The line is centred on the edge, and the clip keeps its inner half.
            drawRect(color = color, style = Stroke(width = 3.dp.toPx()))
        },
    )
}
