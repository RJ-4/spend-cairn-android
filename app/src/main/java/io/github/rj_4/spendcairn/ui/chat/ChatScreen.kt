package io.github.rj_4.spendcairn.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.expense.ProfileButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Width of the drawing, in dp and in the units of its shapes. */
private const val DRAWING_WIDTH = 230

/** Height of the drawing, in dp and in the units of its shapes. */
private const val DRAWING_HEIGHT = 170

/** The back bubble and its tail, from the design. The bubble starts 6 units in and down. */
private const val BACK_TAIL = "M34 84L22 122L66 96Z"
private const val BACK_BUBBLE = "M0 51.52C0 12.88 15 0 63 0.92S139.5 3.22 150 42.32" +
    "S135 92 94.5 91.08S0 90.16 0 51.52Z"

/** The front bubble and its tail, from the design. The bubble starts 96 in and 76 down. */
private const val FRONT_TAIL = "M176 138L206 164L200 122Z"
private const val FRONT_BUBBLE = "M0 39.2C0 9.8 12.8 0 43.52 0.7S119.04 4.9 128 32.2" +
    "S115.2 70 89.6 69.3S0 68.6 0 39.2Z"

/**
 * The Chat tab until chat is built (CHAT-1): its title, the avatar and "Coming soon". The middle
 * scrolls, so that nothing is cut off on a low screen or with large text.
 *
 * Throws no exceptions.
 *
 * @param initial letter of the avatar.
 * @param onProfile called when the user taps the avatar.
 * @param bottomBar the bar under the screen.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun ChatScreen(
    initial: String,
    onProfile: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TaxiTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 6.dp),
        ) {
            Text(
                text = stringResource(R.string.chat_title),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 1.2.em),
                color = colors.ink,
                modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
            )
            ProfileButton(initial, onProfile, Modifier.padding(end = 6.dp))
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 50.dp),
        ) {
            Bubbles()
            Text(
                text = stringResource(R.string.chat_coming_soon),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, lineHeight = 1.25.em),
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
        }
        bottomBar()
    }
}

/**
 * Two speech bubbles shaped as stones, with three dots in the front one. It is decoration only, so
 * TalkBack skips it.
 *
 * Throws no exceptions.
 */
@Composable
private fun Bubbles() {
    val colors = TaxiTheme.colors
    Canvas(Modifier.size(DRAWING_WIDTH.dp, DRAWING_HEIGHT.dp)) {
        fun path(data: String) = PathParser().parsePathString(data).toPath()
        scale(size.width / DRAWING_WIDTH, pivot = Offset.Zero) {
            drawPath(path(BACK_TAIL), colors.s2)
            translate(6f, 6f) { drawPath(path(BACK_BUBBLE), colors.s2) }
            drawPath(path(FRONT_TAIL), colors.s1)
            translate(96f, 76f) {
                val bubble = path(FRONT_BUBBLE)
                drawPath(bubble, colors.s1)
                drawPath(bubble, colors.bg, style = Stroke(1.5f))
            }
            listOf(136f, 160f, 184f).forEach { x -> drawCircle(colors.on, 5f, Offset(x, 112f)) }
        }
    }
}
