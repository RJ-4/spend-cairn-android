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
 * The screens that the bottom bar switches between. The design's Analysis and Chat come later.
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
}

/**
 * The bar at the bottom of Home and of the expense list, `.nav` in the design: the two screens,
 * and the add button between them.
 *
 * Throws no exceptions.
 *
 * @param selected the screen that is shown.
 * @param onSelect called with the screen that the user taps.
 * @param onAdd called when the user taps the add button.
 */
@Composable
internal fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit, onAdd: () -> Unit) {
    val colors = TaxiTheme.colors
    val add = stringResource(R.string.add_expense)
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
            TabButton(Tab.EXPENSES, selected == Tab.EXPENSES, onSelect, Modifier.weight(1f))
        }
    }
}

/**
 * One screen of the bar. The chosen one has thicker lines and bolder words, so that its colour is
 * not the only sign.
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
                fontSize = 12.sp,
                lineHeight = 1.35.em,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = color,
            textAlign = TextAlign.Center,
        )
    }
}
