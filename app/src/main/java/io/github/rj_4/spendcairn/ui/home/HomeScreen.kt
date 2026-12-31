package io.github.rj_4.spendcairn.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.Summary
import io.github.rj_4.spendcairn.data.SummaryPeriod
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.ProfileButton
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.expenseform.Choices
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.session.stonePath
import io.github.rj_4.spendcairn.ui.theme.Hind
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.math.BigDecimal

/**
 * The home screen, as `home.png` and `empty.png` in the design, without the tabs whose screens do
 * not exist yet.
 *
 * Throws no exceptions.
 *
 * @param state the period, the view and what the server answered.
 * @param initial letter of the user's avatar.
 * @param scroll where the screen is scrolled to.
 * @param onEarlier called when the user taps the arrow back.
 * @param onLater called when the user taps the arrow forward.
 * @param onChoosePeriod called when the user taps the title.
 * @param onView called when the user switches between the two views.
 * @param onCategory called with the category of the stone that the user taps.
 * @param onRetry called to ask for the summary again.
 * @param onAdd called when the user taps "Add expense" for an empty period.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the screen.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun HomeScreen(
    state: HomeState,
    initial: String,
    scroll: ScrollState,
    onEarlier: () -> Unit,
    onLater: () -> Unit,
    onChoosePeriod: () -> Unit,
    onView: (HomeView) -> Unit,
    onCategory: (Category) -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onProfile: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
    ) {
        PeriodHeader(state, initial, onEarlier, onLater, onChoosePeriod, onProfile)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
            when (val content = state.content) {
                HomeContent.Loading -> Spinner(Modifier.fillMaxWidth().padding(top = 96.dp))
                is HomeContent.Failed -> LoadFailed(content.failure, onRetry)
                is HomeContent.Loaded -> {
                    val summary = content.summary
                    Totals(summary, state.view)
                    if (summary.hasExpenses) {
                        Views(state.view, onView)
                        CategoryPile(
                            categories = when (state.view) {
                                HomeView.MY_EXPENSES -> summary.myExpenseCategories
                                HomeView.TOTAL_PAID -> summary.totalPaidCategories
                            },
                            onCategory = onCategory,
                        )
                    } else {
                        Empty(onAdd)
                    }
                }
            }
        }
        bottomBar()
    }
}

/**
 * The arrows, the title that opens the panel of periods, and the avatar, `.per` in the design.
 * With large text the avatar goes above, so that the title has the width of the screen.
 *
 * Throws no exceptions.
 *
 * @param state the period and what the server answered.
 * @param initial letter of the avatar.
 * @param onEarlier called when the user taps the arrow back.
 * @param onLater called when the user taps the arrow forward.
 * @param onChoosePeriod called when the user taps the title.
 * @param onProfile called when the user taps the avatar.
 */
@Composable
private fun PeriodHeader(
    state: HomeState,
    initial: String,
    onEarlier: () -> Unit,
    onLater: () -> Unit,
    onChoosePeriod: () -> Unit,
    onProfile: () -> Unit,
) {
    val large = LocalDensity.current.fontScale >= LARGE_TEXT
    val arrows = state.filter.period.hasEarlier
    val period: @Composable (Modifier) -> Unit = { modifier ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
            if (arrows) Arrow(R.drawable.ic_back, R.string.home_previous, true, onEarlier)
            val title = if (large) {
                Modifier.weight(1f)
            } else {
                // As in the design, the arrows stay at their places while the title changes.
                Modifier.weight(1f, fill = false).widthIn(min = 184.dp)
            }
            PeriodTitle(periodTitle(state), onChoosePeriod, title)
            if (arrows) {
                Arrow(R.drawable.ic_next, R.string.home_next, state.filter.back > 0, onLater)
            }
        }
    }
    val frame = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 6.dp)
    if (large) {
        Column(frame) {
            ProfileButton(initial, onProfile, Modifier.align(Alignment.End).padding(end = 6.dp))
            period(Modifier.fillMaxWidth())
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = frame) {
            period(Modifier.weight(1f))
            ProfileButton(initial, onProfile, Modifier.padding(end = 6.dp))
        }
    }
}

/**
 * The title of the period. With the answer it says which days the server took, but "All time" keeps
 * its name. Before that, and after a failure, it names the choice, because the app works out no
 * dates.
 *
 * Throws no exceptions.
 *
 * @param state the period and what the server answered.
 * @return the title.
 */
@Composable
private fun periodTitle(state: HomeState): String {
    val filter = state.filter
    val summary = (state.content as? HomeContent.Loaded)?.summary
    summary?.let { periodText(filter.period, it.from, it.to) }?.let { return it }
    PeriodOption.entries.firstOrNull { it.filter == filter }?.let { return stringResource(it.label) }
    // Further back than "previous", or the days that the user chose: "All time" is one of the
    // named options above. SummaryFilter refuses a custom period without both days.
    val ago = agoText(filter.period)
        ?: return checkNotNull(periodText(filter.period, filter.from!!, filter.to!!))
    return pluralStringResource(ago, filter.back, filter.back)
}

/**
 * An arrow to the period before or after.
 *
 * Throws no exceptions.
 *
 * @param icon the arrow.
 * @param name the string that TalkBack reads.
 * @param enabled whether there is such a period.
 * @param onClick called when the user taps it.
 */
@Composable
private fun Arrow(icon: Int, name: Int, enabled: Boolean, onClick: () -> Unit) {
    // Without a tint of its own, the sign takes the button's colour, faded while it is disabled.
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(contentColor = TaxiTheme.colors.ink),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(name),
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * The name of the period with a chevron, which opens the panel of periods (HOME-1). It is a
 * heading, and TalkBack reads it again when it changes, such as after an arrow (UX-2).
 *
 * Throws no exceptions.
 *
 * @param text the period.
 * @param onClick called when the user taps it.
 * @param modifier gives it its width.
 */
@Composable
private fun PeriodTitle(text: String, onClick: () -> Unit, modifier: Modifier) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .clickable(
                onClickLabel = stringResource(R.string.home_choose_period),
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .semantics { heading() },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp, lineHeight = 1.2.em),
            color = colors.ink,
            textAlign = TextAlign.Center,
            // On the text itself, which is what Android reports as changed.
            modifier = Modifier
                .weight(1f, fill = false)
                .semantics { liveRegion = LiveRegionMode.Polite },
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
 * The main number of the view, with the two other totals below it in smaller text (HOME-2,
 * HOME-3).
 *
 * Throws no exceptions.
 *
 * @param summary the server's answer.
 * @param view which total is the main one.
 */
@Composable
private fun Totals(summary: Summary, view: HomeView) {
    val totals = summary.totals
    val mine = view == HomeView.MY_EXPENSES
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)) {
        MainTotal(
            name = stringResource(if (mine) R.string.list_my_expenses else R.string.list_total_paid),
            amount = if (mine) totals.myExpenseAmount else totals.totalPaidAmount,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            if (mine) {
                SmallTotal(R.string.list_total_paid, totals.totalPaidAmount)
            } else {
                SmallTotal(R.string.list_my_expenses, totals.myExpenseAmount)
            }
            SmallTotal(R.string.list_pending_back, totals.pendingBackAmount)
        }
    }
}

/**
 * The main number with its name, which TalkBack reads together. It becomes smaller instead of
 * breaking between its digits.
 *
 * Throws no exceptions.
 *
 * @param name what it is the total of.
 * @param amount the total.
 */
@Composable
private fun MainTotal(name: String, amount: BigDecimal) {
    val colors = TaxiTheme.colors
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mute,
        )
        BasicText(
            text = large(formatAmount(amount)),
            style = MaterialTheme.typography.titleLarge.copy(
                color = colors.ink,
                lineHeight = 1.25.em,
                letterSpacing = (-0.01).em,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                    mode = LineHeightStyle.Mode.Tight,
                ),
            ),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 42.sp, stepSize = 1.sp),
        )
    }
}

/**
 * An amount as the design writes its largest ones: the rupee sign in Hind, whose sign is clearer,
 * and the paise smaller.
 *
 * Throws no exceptions.
 *
 * @param amount the amount as text, with the rupee sign in front.
 * @return the styled text.
 */
private fun large(amount: String): AnnotatedString = buildAnnotatedString {
    val point = amount.indexOf('.').let { if (it < 0) amount.length else it }
    withStyle(
        SpanStyle(
            fontFamily = Hind,
            fontWeight = FontWeight.SemiBold,
            fontSize = 0.92.em,
            letterSpacing = 0.05.em,
        ),
    ) { append(amount.take(1)) }
    append(amount.substring(1, point))
    withStyle(SpanStyle(fontSize = 0.55.em)) { append(amount.substring(point)) }
}

/**
 * A smaller total: its name and, in bolder text, its amount.
 *
 * Throws no exceptions.
 *
 * @param name the string of its name.
 * @param amount the total.
 */
@Composable
private fun SmallTotal(name: Int, amount: BigDecimal) {
    val colors = TaxiTheme.colors
    val label = stringResource(name)
    Text(
        text = buildAnnotatedString {
            append(label)
            append(' ')
            withStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.SemiBold)) {
                append(formatAmount(amount))
            }
        },
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
        color = colors.mute,
    )
}

/**
 * The switch between "My expenses" and "Total paid" (HOME-3).
 *
 * Throws no exceptions.
 *
 * @param view the chosen view.
 * @param onView called with the view that the user taps.
 */
@Composable
private fun Views(view: HomeView, onView: (HomeView) -> Unit) {
    Box(Modifier.padding(horizontal = 18.dp)) {
        Choices(
            options = listOf(
                stringResource(R.string.list_my_expenses),
                stringResource(R.string.list_total_paid),
            ),
            selected = view.ordinal,
            onChoose = { onView(HomeView.entries[it]) },
            enabled = true,
            weights = listOf(1f, 1f),
        )
    }
}

/**
 * What an empty period shows: one stone on the ground, a short message and a button (HOME-6).
 *
 * Throws no exceptions.
 *
 * @param onAdd called when the user taps "Add expense".
 */
@Composable
private fun Empty(onAdd: () -> Unit) {
    val colors = TaxiTheme.colors
    val large = LocalDensity.current.fontScale >= LARGE_TEXT
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
    ) {
        Spacer(Modifier.height(if (large) 24.dp else 96.dp))
        // Decoration only, so TalkBack skips it. The stone and its place are those of the design.
        Canvas(Modifier.size(100.dp, 27.dp)) {
            drawPath(stonePath(size.width, 28.dp.toPx(), seed = 4), colors.s3)
        }
        Box(Modifier.fillMaxWidth().height(14.dp).background(colors.gr))
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, lineHeight = 1.25.em),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(start = 18.dp, end = 18.dp, top = 24.dp)
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Text(
            text = stringResource(R.string.home_empty_text),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = colors.mute,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 20.dp),
        )
        Button(
            onClick = onAdd,
            shape = Corners,
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 8.dp),
            modifier = Modifier.heightIn(min = 50.dp),
        ) {
            Text(
                text = stringResource(R.string.add_expense),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
