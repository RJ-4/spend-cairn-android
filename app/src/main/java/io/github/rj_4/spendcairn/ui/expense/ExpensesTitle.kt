package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** The two tabs of the Expenses page (COL-4). */
internal enum class ExpensesTab {
    EXPENSES,
    COLLECTIONS,
}

/** The test tag of the row of the two tabs, which tells them from the tabs of the bottom bar. */
const val EXPENSES_TABS_TAG = "expensesTabs"

/**
 * The largest size of the names of the tabs. Both still fit a phone 320 dp wide at it, on two lines,
 * without breaking a word.
 */
private val LargestName = 26.dp

/**
 * The top of the Expenses page: its two tabs as the title, the search icon and the avatar that
 * opens Profile. The chosen tab is underlined, and is the heading of the page.
 *
 * Throws no exceptions.
 *
 * @param shown the chosen tab.
 * @param onShow called with the other tab when the user taps it.
 * @param searchName what TalkBack calls the search icon.
 * @param onSearch called when the user taps the search icon.
 * @param initial letter of the avatar.
 * @param onProfile called when the user taps the avatar.
 */
@Composable
internal fun ExpensesTitle(
    shown: ExpensesTab,
    onShow: (ExpensesTab) -> Unit,
    searchName: String,
    onSearch: () -> Unit,
    initial: String,
    onProfile: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 6.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f).testTag(EXPENSES_TABS_TAG).selectableGroup(),
        ) {
            ExpensesTab.entries.forEach { tab ->
                Name(
                    text = stringResource(
                        if (tab == ExpensesTab.EXPENSES) R.string.list_title
                        else R.string.collections_tab,
                    ),
                    selected = tab == shown,
                    onClick = { if (tab != shown) onShow(tab) },
                )
            }
        }
        SearchButton(searchName, onSearch)
        ProfileButton(initial, onProfile, Modifier.padding(end = 6.dp))
    }
}

/**
 * The name of one tab. The chosen one is dark and underlined, so that colour is not the only sign.
 *
 * Throws no exceptions.
 *
 * @param text the name.
 * @param selected whether it is the chosen tab.
 * @param onClick called when the user taps it.
 */
@Composable
private fun Name(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = TaxiTheme.colors
    val size = with(LocalDensity.current) { minOf(20.sp.toDp(), LargestName).toSp() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .then(if (selected) Modifier.semantics { heading() } else Modifier)
            .heightIn(min = 48.dp)
            .drawBehind {
                if (selected) {
                    val line = 3.dp.toPx()
                    drawRect(
                        colors.act,
                        Offset(8.dp.toPx(), this.size.height - line),
                        Size(this.size.width - 16.dp.toPx(), line),
                    )
                }
            }
            .padding(horizontal = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = size, lineHeight = 1.2.em),
            color = if (selected) colors.ink else colors.mute,
        )
    }
}
