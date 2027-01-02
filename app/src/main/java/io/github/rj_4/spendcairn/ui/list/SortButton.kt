package io.github.rj_4.spendcairn.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.ui.expense.Choice
import io.github.rj_4.spendcairn.ui.expense.ChoiceSheet
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** What the panel calls an order. */
internal val ExpenseSort.label: Int
    get() = when (this) {
        ExpenseSort.NEWEST -> R.string.sort_newest
        ExpenseSort.OLDEST -> R.string.sort_oldest
        ExpenseSort.AMOUNT_HIGH -> R.string.sort_amount_high
        ExpenseSort.AMOUNT_LOW -> R.string.sort_amount_low
    }

/**
 * The current order, which opens the panel of the orders (LIST-7). TalkBack says "Sort" with it.
 * The panel marks the current one.
 *
 * Throws no exceptions.
 *
 * @param current the order of the list.
 * @param onSort called with the order that the user chooses.
 */
@Composable
internal fun SortButton(current: ExpenseSort, onSort: (ExpenseSort) -> Unit) {
    val colors = TaxiTheme.colors
    val focus = LocalFocusManager.current
    var open by rememberSaveable { mutableStateOf(false) }
    val name = stringResource(current.label)
    val said = stringResource(R.string.sort_button, name)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clickable(role = Role.Button) {
                // A search field that kept the cursor would bring the keyboard back.
                focus.clearFocus()
                open = true
            }
            .semantics(mergeDescendants = true) { contentDescription = said }
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_sort),
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.ink,
            // The button's own name says it, with "Sort".
            modifier = Modifier.clearAndSetSemantics {},
        )
        Icon(
            painter = painterResource(R.drawable.ic_down),
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(18.dp),
        )
    }
    if (open) {
        ChoiceSheet(stringResource(R.string.sort_title), { open = false }) {
            ExpenseSort.entries.forEach { sort ->
                Choice(stringResource(sort.label), sort == current) {
                    open = false
                    onSort(sort)
                }
            }
        }
    }
}
