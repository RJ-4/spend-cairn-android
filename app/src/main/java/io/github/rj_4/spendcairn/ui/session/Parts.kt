package io.github.rj_4.spendcairn.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Corners of buttons and boxes, as `--r` in the design. */
internal val Corners = RoundedCornerShape(8.dp)

/**
 * The main button at the bottom of a screen: black in light mode, yellow in dark mode.
 *
 * Throws no exceptions.
 *
 * @param text what the button does.
 * @param onClick called when the user taps it.
 * @param enabled whether it can be tapped. The [text] must then say why not.
 */
@Composable
internal fun FootButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = Corners,
        modifier = Modifier
            .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 6.dp)
            .fillMaxWidth()
            .heightIn(min = 50.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/**
 * Says why something did not work, with a sign and words, so that the colour is not the only
 * signal. TalkBack reads it when it appears. It lies on the page colour, where red text is easy to
 * read, also on the yellow login panel.
 *
 * Throws no exceptions.
 *
 * @param text what went wrong.
 * @param modifier changes the size or place of the box.
 */
@Composable
internal fun ErrorMessage(text: String, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(TaxiTheme.colors.bg, Corners)
            .padding(12.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_error),
            contentDescription = null,
            tint = TaxiTheme.colors.red,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TaxiTheme.colors.red,
        )
    }
}
