package io.github.rj_4.spendcairn.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * A screen with a pile of stones, a heading, a few words and at most two buttons, as `notopen.png`,
 * `update.png` and `noconn.png` in the design.
 *
 * The picture and text scroll, and the buttons stay at the bottom, so that everything can be
 * reached with the largest text.
 *
 * Throws no exceptions.
 *
 * @param pile the picture.
 * @param title the heading. TalkBack reads it when the screen appears.
 * @param paragraphs the text under it.
 * @param modifier changes the size or place of the screen.
 * @param button text of the button, or `null` for a screen without one.
 * @param onClick called when the user taps the button.
 * @param second text of a second, outlined button, or `null` for none.
 * @param onSecond called when the user taps the second button.
 */
@Composable
internal fun MessageScreen(
    pile: Pile,
    title: String,
    paragraphs: List<String>,
    modifier: Modifier = Modifier,
    button: String? = null,
    onClick: () -> Unit = {},
    second: String? = null,
    onSecond: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // As in the design on a normal screen, and lower when there is little room.
            val pictureHeight = (maxHeight * 0.52f).coerceIn(pile.height(ground = true), 340.dp)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                StonePile(pile, ground = true, Modifier.fillMaxWidth().height(pictureHeight))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading),
                    color = TaxiTheme.colors.ink,
                    modifier = Modifier
                        // Less than in app.css, because Compose keeps a line of Laila as high
                        // as the font, taller than the design's line. The same below it.
                        .padding(start = 18.dp, end = 18.dp, top = 20.dp)
                        .semantics {
                            heading()
                            liveRegion = LiveRegionMode.Polite
                        },
                )
                paragraphs.forEach {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Paragraph),
                        color = TaxiTheme.colors.mute,
                        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp),
                    )
                }
            }
        }
        if (button != null) FootButton(button, onClick)
        if (second != null) FootButton(second, onSecond, outlined = true)
    }
}
