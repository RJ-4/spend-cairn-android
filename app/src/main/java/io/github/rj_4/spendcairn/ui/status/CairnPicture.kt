package io.github.rj_4.spendcairn.ui.status

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Widths of the stones as parts of [CAIRN_WIDTH], top stone first. As `noconn` in the design. */
private val STONE_WIDTHS = listOf(0.34f, 0.6f, 1f)

private const val CAIRN_WIDTH = 180f
private const val STONE_HEIGHT = 34f
private const val GROUND_HEIGHT = 14f

/** Room that the stones and the ground need. */
val CairnHeight = (STONE_WIDTHS.size * STONE_HEIGHT + GROUND_HEIGHT + 4f).dp

/**
 * A small pile of stones on a strip of ground, at the bottom of its space. It is decoration only, so
 * TalkBack skips it. The shapes follow `mini` and `stonePath` in `designs/final/screens.js`.
 *
 * Throws no exceptions.
 *
 * @param modifier sets the size of the picture.
 */
@Composable
fun CairnPicture(modifier: Modifier = Modifier) {
    val colors = TaxiTheme.colors
    val tones = listOf(colors.s1, colors.s2, colors.s3)
    Canvas(modifier) {
        val unit = 1.dp.toPx()
        val groundTop = size.height - GROUND_HEIGHT * unit
        // As in the design, the drawing is 4 higher than its stones and sinks 3 into the ground.
        val cairnTop = groundTop - (STONE_WIDTHS.size * STONE_HEIGHT + 1f) * unit
        val cairnLeft = (size.width - CAIRN_WIDTH * unit) / 2
        drawRect(colors.gr, Offset(0f, groundTop), Size(size.width, GROUND_HEIGHT * unit))
        STONE_WIDTHS.forEachIndexed { index, part ->
            val width = CAIRN_WIDTH * part
            val shift = if (part < 0.9f) (if (index % 2 == 1) 5f else -4f) else 0f
            val path = stonePath(width * unit, (STONE_HEIGHT + 1.5f) * unit, seed = index + 3)
            translate(
                left = cairnLeft + ((CAIRN_WIDTH - width) / 2 + shift) * unit,
                top = cairnTop + index * STONE_HEIGHT * unit,
            ) {
                drawPath(path, tones[index])
                drawPath(path, colors.bg, style = Stroke(1.5f * unit))
            }
        }
    }
}

/**
 * The outline of one stone, a little different for every seed.
 *
 * Throws no exceptions.
 *
 * @param w width in pixels.
 * @param h height in pixels.
 * @param seed number that picks the shape.
 * @return a closed path that starts at the left edge.
 */
private fun stonePath(w: Float, h: Float, seed: Int): Path {
    val a = (seed * 37 % 17) / 100f
    val b = (seed * 53 % 19) / 100f
    return Path().apply {
        moveTo(0f, h * 0.56f)
        cubicTo(0f, h * 0.14f, w * 0.1f, 0f, w * (0.3f + a), h * 0.01f)
        // The next three curves mirror the previous control point, like "S" in SVG.
        cubicTo(
            2 * w * (0.3f + a) - w * 0.1f, 2 * h * 0.01f,
            w * 0.93f, h * (0.02f + b / 2),
            w, h * 0.46f,
        )
        cubicTo(
            2 * w - w * 0.93f, 2 * h * 0.46f - h * (0.02f + b / 2),
            w * 0.9f, h,
            w * (0.6f + b), h * 0.99f,
        )
        cubicTo(
            2 * w * (0.6f + b) - w * 0.9f, 2 * h * 0.99f - h,
            0f, h * 0.98f,
            0f, h * 0.56f,
        )
        close()
    }
}
