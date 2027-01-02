package io.github.rj_4.spendcairn.ui.list

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ExpenseSort
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** What the menu calls an order. */
private val ExpenseSort.label: Int
    get() = when (this) {
        ExpenseSort.NEWEST -> R.string.sort_newest
        ExpenseSort.OLDEST -> R.string.sort_oldest
        ExpenseSort.AMOUNT_HIGH -> R.string.sort_amount_high
        ExpenseSort.AMOUNT_LOW -> R.string.sort_amount_low
    }

/**
 * The square button beside the search field that opens the menu of the orders (LIST-7). It is
 * filled when the order is not newest first, and TalkBack reads the current order with it. The
 * menu marks the current one with a tick.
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
    var open by remember { mutableStateOf(false) }
    val changed = current != ExpenseSort.NEWEST
    // The menu opens at this box.
    Box {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(Corners)
                .background(if (changed) colors.act else colors.bg)
                .border(1.dp, if (changed) colors.act else colors.edge, Corners)
                .clickable(role = Role.Button) {
                    // A search field that kept the cursor would bring the keyboard back.
                    focus.clearFocus()
                    open = true
                },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sort),
                contentDescription = stringResource(
                    R.string.sort_button,
                    stringResource(current.label),
                ),
                tint = if (changed) colors.on else colors.ink,
                modifier = Modifier.size(22.dp),
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = Corners,
            containerColor = colors.sf,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, colors.line),
        ) {
            ExpenseSort.entries.forEach { sort ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(sort.label),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    onClick = {
                        open = false
                        onSort(sort)
                    },
                    trailingIcon = {
                        // The others keep the room, so that no name moves when the tick does.
                        Box(Modifier.size(20.dp)) {
                            if (sort == current) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    },
                    colors = MenuDefaults.itemColors(
                        textColor = colors.ink,
                        trailingIconColor = colors.ink,
                    ),
                    modifier = Modifier.semantics { selected = sort == current },
                )
            }
        }
    }
}
