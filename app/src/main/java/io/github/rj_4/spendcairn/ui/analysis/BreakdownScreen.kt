package io.github.rj_4.spendcairn.ui.analysis

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Breakdown
import io.github.rj_4.spendcairn.data.CategoryShare
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.CategoryBadge
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.Message
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.expense.label
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.list.datesText
import io.github.rj_4.spendcairn.ui.list.label
import io.github.rj_4.spendcairn.ui.theme.Hind
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal

/** Ends of a bar. */
private val BarEnds = RoundedCornerShape(3.dp)

/**
 * The Breakdown tab, as `breakdown.png` in the design: the period and the view, the days with
 * their total, and each category with its amount, bar and percentage (ANA-1). All numbers are the
 * server's. The bar stays while the rest scrolls, unless large text makes it too high for that.
 *
 * Throws no exceptions.
 *
 * @param state the period and what the server answered for it.
 * @param view which total and categories to show (ANA-6).
 * @param scroll where the tab is scrolled to.
 * @param onChoosePeriod called when the user taps the period.
 * @param onChooseView called when the user taps the view.
 * @param onRetry called to ask for the breakdown again.
 */
@Composable
internal fun BreakdownScreen(
    state: BreakdownState,
    view: AnalysisView,
    scroll: ScrollState,
    onChoosePeriod: () -> Unit,
    onChooseView: () -> Unit,
    onRetry: () -> Unit,
) {
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    val from = state.period.from
    val to = state.period.to
    // A custom period has both dates, which ReportPeriod makes sure of.
    val period = if (state.period.period == ListPeriod.CUSTOM) {
        datesText(from!!, to!!)
    } else {
        stringResource(state.period.period.label)
    }
    val periodAction = stringResource(R.string.analysis_change_period)
    val bar: @Composable () -> Unit = {
        AnalysisBar(period, onChoosePeriod, periodAction, view, onChooseView, stacked = largeText)
    }
    Column(Modifier.fillMaxSize()) {
        if (!largeText) bar()
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
            if (largeText) bar()
            when (val content = state.content) {
                BreakdownContent.Loading -> Spinner(Modifier.fillMaxWidth().padding(top = 96.dp))
                is BreakdownContent.Failed -> LoadFailed(content.failure, onRetry)
                is BreakdownContent.Loaded ->
                    Loaded(content.breakdown, view, state.period.period)
            }
        }
    }
}

/**
 * The answer: a message for a period without expenses, else its total and categories.
 *
 * Throws no exceptions.
 *
 * @param breakdown the server's answer.
 * @param view which of its views to show.
 * @param period the kind of period, because "All time" is titled by its name.
 */
@Composable
private fun Loaded(breakdown: Breakdown, view: AnalysisView, period: ListPeriod) {
    if (!breakdown.hasExpenses) {
        Message(
            title = stringResource(R.string.analysis_empty_title),
            text = stringResource(R.string.analysis_empty_text),
            button = null,
            onClick = {},
        )
        return
    }
    val totals = when (view) {
        AnalysisView.MY_EXPENSES -> breakdown.myExpenses
        AnalysisView.TOTAL_PAID -> breakdown.totalPaid
    }
    val title = if (period == ListPeriod.ALL_TIME) {
        stringResource(R.string.period_all_time)
    } else {
        spanText(breakdown.from, breakdown.to)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        Total(title, totals.total)
        // Expenses that were all paid for others add up to 0 in "My expenses".
        if (totals.categories.isEmpty()) {
            Text(
                text = stringResource(R.string.analysis_none_in_view),
                style = MaterialTheme.typography.bodyLarge,
                color = TaxiTheme.colors.mute,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
        totals.categories.forEachIndexed { index, share ->
            if (index > 0) HorizontalDivider(color = TaxiTheme.colors.line)
            Share(share)
        }
    }
}

/**
 * The days of the period and their total, `.ht` in the design. The total goes under the days when
 * both do not fit side by side.
 *
 * Throws no exceptions.
 *
 * @param title the days, in words.
 * @param total the server's total.
 */
@Composable
private fun Total(title: String, total: BigDecimal) {
    val colors = TaxiTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp, lineHeight = 1.3.em),
            color = colors.ink,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .padding(end = 12.dp)
                .semantics { heading() },
        )
        Text(
            // The rupee sign is always in Hind, also next to Laila digits.
            text = buildAnnotatedString {
                val amount = formatAmount(total)
                withStyle(SpanStyle(fontFamily = Hind)) { append(amount.take(1)) }
                append(amount.drop(1))
            },
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 1.2.em),
            color = colors.ink,
        )
    }
}

/**
 * One category, `.br` in the design: its badge, name and amount over a bar and the percentage.
 * TalkBack reads them together. The bar only repeats the percentage.
 *
 * Throws no exceptions.
 *
 * @param share the category's part.
 */
@Composable
private fun Share(share: CategoryShare) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 55.dp)
            .padding(vertical = 4.dp),
    ) {
        CategoryBadge(share.category)
        Column(Modifier.weight(1f)) {
            // The amount keeps its width, and goes under a long name.
            FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(share.category.label),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 1.3.em),
                    color = colors.ink,
                    modifier = Modifier.padding(end = 10.dp),
                )
                Text(
                    text = formatAmount(share.amount),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 1.3.em,
                    ),
                    color = colors.ink,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.weight(1f).height(5.dp).clip(BarEnds).background(colors.soft)) {
                    Box(
                        Modifier
                            .fillMaxWidth(barPart(share.percentage))
                            .fillMaxHeight()
                            .clip(BarEnds)
                            .background(colors.act),
                    )
                }
                Text(
                    text = stringResource(R.string.analysis_percentage, share.percentage),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = colors.mute,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 44.dp),
                )
            }
        }
    }
}
