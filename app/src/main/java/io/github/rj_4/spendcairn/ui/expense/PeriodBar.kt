package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The bar with the period of a list, `.pbar` in the design: the title, which opens the panel of
 * periods, between the arrows to the period before and after. TalkBack reads the title again when
 * it changes, such as after an arrow (UX-2). With something at the end, such as the sort button of
 * the collections, the title and arrows stand at the start.
 *
 * Throws no exceptions.
 *
 * @param title the shown period.
 * @param arrows whether the period has one of the same kind before it.
 * @param laterEnabled whether there is a period after it, which none is after the current one.
 * @param onEarlier called when the user taps the arrow back.
 * @param onLater called when the user taps the arrow forward.
 * @param onChoose called when the user taps the title.
 * @param modifier changes the size or place of the bar.
 * @param end what stands at the end of the bar, or `null`.
 */
@Composable
internal fun PeriodBar(
    title: String,
    arrows: Boolean,
    laterEnabled: Boolean,
    onEarlier: () -> Unit,
    onLater: () -> Unit,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
    end: (@Composable () -> Unit)? = null,
) {
    val colors = TaxiTheme.colors
    Column(modifier.fillMaxWidth().background(colors.soft)) {
        HorizontalDivider(color = colors.line)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = if (end == null) 6.dp else 0.dp),
        ) {
            if (end == null) {
                Period(title, arrows, laterEnabled, onEarlier, onLater, onChoose, fill = true)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Period(title, arrows, laterEnabled, onEarlier, onLater, onChoose, fill = false)
                }
                end()
            }
        }
        HorizontalDivider(color = colors.line)
    }
}

/**
 * The arrows and the title of [PeriodBar].
 *
 * Throws no exceptions.
 *
 * @param title the shown period.
 * @param arrows whether the period has one of the same kind before it.
 * @param laterEnabled whether there is a period after it.
 * @param onEarlier called when the user taps the arrow back.
 * @param onLater called when the user taps the arrow forward.
 * @param onChoose called when the user taps the title.
 * @param fill whether the title takes all the room between the arrows.
 */
@Composable
private fun RowScope.Period(
    title: String,
    arrows: Boolean,
    laterEnabled: Boolean,
    onEarlier: () -> Unit,
    onLater: () -> Unit,
    onChoose: () -> Unit,
    fill: Boolean,
) {
    val colors = TaxiTheme.colors
    if (arrows) BarArrow(R.drawable.ic_back, R.string.home_previous, true, onEarlier)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        modifier = Modifier
            .weight(1f, fill = fill)
            .clickable(
                onClickLabel = stringResource(R.string.home_choose_period),
                role = Role.Button,
                onClick = onChoose,
            )
            .heightIn(min = 48.dp)
            // Alone at the start, the title keeps away from the edge.
            .padding(start = if (!fill && !arrows) 12.dp else 0.dp)
            .semantics { heading() },
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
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
    if (arrows) BarArrow(R.drawable.ic_next, R.string.home_next, laterEnabled, onLater)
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
private fun BarArrow(icon: Int, name: Int, enabled: Boolean, onClick: () -> Unit) {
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
