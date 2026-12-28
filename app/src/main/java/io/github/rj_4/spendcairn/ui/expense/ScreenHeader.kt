package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The top of the expense form, the filter screen and the date picker, `.top` in the design: a
 * cross or a back arrow, a heading and maybe an action.
 *
 * Throws no exceptions.
 *
 * @param title the heading.
 * @param onClose called when the user taps the cross or the arrow.
 * @param enabled whether the screen can be closed.
 * @param back whether it shows the arrow back in place of the cross.
 * @param action what stands at the right.
 */
@Composable
internal fun ScreenHeader(
    title: String,
    onClose: () -> Unit,
    enabled: Boolean = true,
    back: Boolean = false,
    action: @Composable () -> Unit = {},
) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 6.dp),
    ) {
        // Without a tint of its own, the sign takes the button's colour, faded while it is disabled.
        IconButton(
            onClick = onClose,
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(contentColor = colors.ink),
        ) {
            Icon(
                painter = painterResource(if (back) R.drawable.ic_back else R.drawable.ic_close),
                contentDescription = stringResource(if (back) R.string.back else R.string.close),
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 1.2.em),
            color = colors.ink,
            modifier = Modifier.weight(1f).padding(start = 2.dp).semantics { heading() },
        )
        action()
    }
}
