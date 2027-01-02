package io.github.rj_4.spendcairn.ui.signedin

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** The uneven round shape of the add button, as `.plus` in the design. */
private val AddShape = RoundedCornerShape(28.dp, 24.dp, 28.dp, 23.dp)

/**
 * The largest size of the words of the bar. The four of them still fit side by side at it on a
 * phone 320 dp wide: each then has 59.5 dp, and "Expenses" in bold is 4.1 times the size wide.
 */
private val LargestLabel = 14.dp

/**
 * The screens that the bottom bar switches between. Chat only says that it is coming (CHAT-1).
 *
 * @property label the string of its name.
 * @property icon its icon.
 * @property selectedIcon its icon with thicker lines, for when it is the chosen one.
 */
internal enum class Tab(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    HOME(R.string.nav_home, R.drawable.ic_home, R.drawable.ic_home_selected),
    EXPENSES(R.string.nav_expenses, R.drawable.ic_list, R.drawable.ic_list_selected),
    ANALYSIS(R.string.nav_analysis, R.drawable.ic_chart, R.drawable.ic_chart_selected),
    CHAT(R.string.nav_chat, R.drawable.ic_chat, R.drawable.ic_chat_selected),
}

/**
 * The bar at the bottom of Home, the expense list, Analysis and Chat, `.nav` in the design: Home
 * and the list, the add button, and Analysis and Chat.
 *
 * Throws no exceptions.
 *
 * @param selected the screen that is shown.
 * @param onSelect called with the screen that the user taps.
 * @param addsCollection whether the add button adds a collection, not an expense (COL-4).
 * @param onAdd called when the user taps the add button.
 */
@Composable
internal fun BottomBar(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    addsCollection: Boolean = false,
    onAdd: () -> Unit,
) {
    val colors = TaxiTheme.colors
    val add = stringResource(
        if (addsCollection) R.string.collections_new else R.string.add_expense,
    )
    Column(Modifier.fillMaxWidth().background(colors.sf)) {
        HorizontalDivider(color = colors.line)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(min = 67.dp)
                .padding(horizontal = 4.dp)
                .selectableGroup(),
        ) {
            TabButton(Tab.HOME, selected == Tab.HOME, onSelect, Modifier.weight(1f))
            TabButton(Tab.EXPENSES, selected == Tab.EXPENSES, onSelect, Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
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
            TabButton(Tab.ANALYSIS, selected == Tab.ANALYSIS, onSelect, Modifier.weight(1f))
            TabButton(Tab.CHAT, selected == Tab.CHAT, onSelect, Modifier.weight(1f))
        }
    }
}

/**
 * One screen of the bar. The chosen one has thicker lines and bolder words, so that its colour is
 * not the only sign. Its words grow with the phone's font size only up to [LargestLabel], or
 * "Expenses" would break in the middle.
 *
 * Throws no exceptions.
 *
 * @param tab the screen.
 * @param selected whether it is shown.
 * @param onSelect called with [tab] when the user taps it.
 * @param modifier gives the button its place.
 */
@Composable
private fun TabButton(tab: Tab, selected: Boolean, onSelect: (Tab) -> Unit, modifier: Modifier) {
    val colors = TaxiTheme.colors
    val color = if (selected) colors.ink else colors.mute
    val size = with(LocalDensity.current) { minOf(12.sp.toDp(), LargestLabel).toSp() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        modifier = modifier
            .selectable(selected, role = Role.Tab) { onSelect(tab) }
            .heightIn(min = 56.dp),
    ) {
        Icon(
            painter = painterResource(if (selected) tab.selectedIcon else tab.icon),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = stringResource(tab.label),
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = size,
                lineHeight = 1.35.em,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = color,
            textAlign = TextAlign.Center,
        )
    }
}
