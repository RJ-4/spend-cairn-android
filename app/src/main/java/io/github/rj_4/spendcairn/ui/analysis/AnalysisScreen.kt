package io.github.rj_4.spendcairn.ui.analysis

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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.expense.ProfileButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Space on each side of a tab's name. */
private val TabSpace = 4.dp

/**
 * The frame of the Analysis screen, as the top of `breakdown.png` in the design: the title with
 * the avatar, the tabs, the tab's own content and the bottom bar. Tabs whose names do not fit side
 * by side go on a further line, so that large text breaks no word.
 *
 * Throws no exceptions.
 *
 * @param initial letter of the user's avatar.
 * @param onProfile called when the user taps the avatar.
 * @param tab the shown tab.
 * @param onTab called when the user taps a tab.
 * @param bottomBar the bar under the screen.
 * @param modifier changes the size or place of the screen.
 * @param content what the chosen tab shows.
 */
@Composable
internal fun AnalysisScreen(
    initial: String,
    onProfile: () -> Unit,
    tab: AnalysisTab,
    onTab: (AnalysisTab) -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = TaxiTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 6.dp),
        ) {
            Text(
                text = stringResource(R.string.analysis_title),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 1.2.em),
                color = colors.ink,
                modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
            )
            ProfileButton(initial, onProfile, Modifier.padding(end = 6.dp))
        }
        Tabs(tab, onTab)
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        bottomBar()
    }
}

/**
 * The tabs, as many on a line as fit with equal widths without breaking a name. A `FlowRow` with
 * weights alone is not enough: it wraps by each name's own width, then gives all the same width.
 *
 * Throws no exceptions.
 *
 * @param tab the shown tab.
 * @param onTab called when the user taps a tab.
 */
@Composable
private fun Tabs(tab: AnalysisTab, onTab: (AnalysisTab) -> Unit) {
    val names = AnalysisTab.entries.map { stringResource(it.label) }
    val measurer = rememberTextMeasurer()
    val style = tabStyle(selected = true)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val widest = with(LocalDensity.current) {
            names.maxOf { measurer.measure(it, style, softWrap = false).size.width }.toDp()
        }
        val perLine = (names.size downTo 2).firstOrNull { widest + TabSpace * 2 < maxWidth / it } ?: 1
        FlowRow(Modifier.fillMaxWidth().selectableGroup(), maxItemsInEachRow = perLine) {
            AnalysisTab.entries.forEachIndexed { index, each ->
                TabTitle(
                    text = names[index],
                    selected = each == tab,
                    onClick = { onTab(each) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * How the name of a tab is written.
 *
 * Throws no exceptions.
 *
 * @param selected whether the tab is shown, which makes it bold.
 * @return the style.
 */
@Composable
private fun tabStyle(selected: Boolean): TextStyle = MaterialTheme.typography.bodyLarge.copy(
    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
    lineHeight = 1.2.em,
)

/**
 * One tab of the screen, as `.tabs` in the design. The chosen one is bold and underlined, so that
 * its colour is not the only sign.
 *
 * Throws no exceptions.
 *
 * @param text its name.
 * @param selected whether it is shown.
 * @param onClick called when the user taps it.
 * @param modifier gives the tab its place.
 */
@Composable
private fun TabTitle(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = TaxiTheme.colors
    Column(modifier.selectable(selected, role = Role.Tab, onClick = onClick)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().heightIn(min = 45.dp).padding(horizontal = TabSpace),
        ) {
            Text(
                text = text,
                style = tabStyle(selected),
                color = if (selected) colors.ink else colors.mute,
                textAlign = TextAlign.Center,
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (selected) colors.act else colors.bg),
        )
    }
}

/**
 * The bar under the tabs, `.fbar` in the design: what the tab shows on the left, such as a period,
 * and the view that all tabs share on the right (ANA-6).
 *
 * Throws no exceptions.
 *
 * @param first what the tab chooses, such as `Current month`.
 * @param onFirst called when the user taps it.
 * @param firstAction what TalkBack says a tap on [first] does.
 * @param view the shared view.
 * @param onView called when the user taps the view.
 * @param stacked whether the two go under each other, so that large text breaks no word.
 * @param above a further choice on a line of its own above the two, or `null` for none.
 * @param onAbove called when the user taps [above].
 * @param aboveAction what TalkBack says a tap on [above] does.
 */
@Composable
internal fun AnalysisBar(
    first: String,
    onFirst: () -> Unit,
    firstAction: String,
    view: AnalysisView,
    onView: () -> Unit,
    stacked: Boolean,
    above: String? = null,
    onAbove: () -> Unit = {},
    aboveAction: String = "",
) {
    // The line colour shows through the gaps.
    val bar = Modifier.fillMaxWidth().background(TaxiTheme.colors.line).padding(vertical = 1.dp)
    val gaps = Arrangement.spacedBy(1.dp)
    val second = stringResource(view.label)
    val secondAction = stringResource(R.string.analysis_change_view)
    Column(bar, verticalArrangement = gaps) {
        if (above != null) BarButton(above, aboveAction, onAbove, Modifier.fillMaxWidth())
        if (stacked) {
            BarButton(first, firstAction, onFirst, Modifier.fillMaxWidth())
            BarButton(second, secondAction, onView, Modifier.fillMaxWidth())
        } else {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = gaps) {
                BarButton(first, firstAction, onFirst, Modifier.weight(1f).fillMaxHeight())
                BarButton(second, secondAction, onView, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/**
 * One half of the bar.
 *
 * Throws no exceptions.
 *
 * @param text what is chosen.
 * @param action what TalkBack says a tap does.
 * @param onClick called when the user taps it.
 * @param modifier changes the size or place of the button.
 */
@Composable
private fun BarButton(text: String, action: String, onClick: () -> Unit, modifier: Modifier) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .background(colors.soft)
            .clickable(onClickLabel = action, role = Role.Button, onClick = onClick)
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
