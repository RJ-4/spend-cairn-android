package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** The uneven round shape of the avatar, as `.av` in the design. */
private val AvatarShape = RoundedCornerShape(19.dp, 16.dp, 20.dp, 15.dp)

/**
 * The user's avatar with its menu, at the top of Home and of the expense list. The menu has
 * "Log out".
 *
 * Throws no exceptions.
 *
 * @param initial letter of the avatar.
 * @param onLogOut called when the user chooses "Log out".
 * @param modifier changes the place of the avatar.
 */
@Composable
internal fun AccountMenu(initial: String, onLogOut: () -> Unit, modifier: Modifier = Modifier) {
    val colors = TaxiTheme.colors
    var open by remember { mutableStateOf(false) }
    val menu = stringResource(R.string.list_account_menu)
    Box(modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clickable(onClickLabel = menu, role = Role.Button) { open = true }
                .semantics { contentDescription = menu },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).background(colors.act, AvatarShape),
            ) {
                // A picture of a letter: it keeps the size of its circle.
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = with(LocalDensity.current) { 15.dp.toSp() },
                        lineHeight = 1.em,
                    ),
                    color = colors.on,
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.log_out)) },
                onClick = {
                    open = false
                    onLogOut()
                },
            )
        }
    }
}
