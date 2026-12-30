package io.github.rj_4.spendcairn.ui.session

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Height of the strip of ground under the stones. */
private const val GROUND_HEIGHT = 14f

/** A pile that would have to shrink below this part of its size is left out. */
private const val SMALLEST_SCALE = 0.3f

/**
 * The shape of a decorative pile of stones, with the sizes of `designs/final/screens.js`.
 *
 * @property stones width of each stone as a part of [width], top stone first.
 * @property width width of a stone of size 1, in dp.
 * @property stoneHeight height of one stone, in dp.
 */
internal enum class Pile(val stones: List<Float>, val width: Float, val stoneHeight: Float) {
    /** The tall pile of the login screen. */
    Login(listOf(0.16f, 0.26f, 0.36f, 0.5f, 0.66f, 0.82f, 1f), 230f, 42f),

    /** One stone, for "not open yet". */
    NotOpen(listOf(1f), 180f, 34f),

    /** Four stones, for "update required". */
    Update(listOf(0.3f, 0.5f, 0.72f, 1f), 180f, 34f),

    /** Three stones, for "no connection". */
    NoConnection(listOf(0.34f, 0.6f, 1f), 180f, 34f),

    /** Two stones, for a server that could not do what was asked. */
    Unavailable(listOf(0.5f, 1f), 180f, 34f),

    /** Three small stones, beside the user's name on Profile. */
    Profile(listOf(0.4f, 0.7f, 1f), 70f, 17f),

    /** Two stones, for the deletion of the account. */
    Delete(listOf(0.5f, 1f), 150f, 30f),
}

/**
 * The colours of a pile.
 *
 * @property stones colours of the stones from the top, used again from the first if there are more.
 * @property gap outline of each stone, the colour behind the pile.
 * @property ground the strip under the stones.
 */
internal data class PilePaint(val stones: List<Color>, val gap: Color, val ground: Color)

/**
 * The colours of a pile on the page.
 *
 * Throws no exceptions.
 *
 * @return the colours of the theme.
 */
@Composable
private fun pagePaint(): PilePaint {
    val colors = TaxiTheme.colors
    return PilePaint(
        listOf(colors.s1, colors.s2, colors.s3, colors.s4, colors.s5),
        gap = colors.bg,
        ground = colors.gr,
    )
}

/**
 * The height that a pile needs at its full size.
 *
 * Throws no exceptions.
 *
 * @param ground whether there is a strip of ground under it.
 * @return the height.
 */
internal fun Pile.height(ground: Boolean): Dp =
    (stones.size * stoneHeight + 1f + if (ground) GROUND_HEIGHT else 0f).dp

/**
 * A pile of stones at the bottom of its space, smaller when the space is too low for it. It is
 * decoration only, so TalkBack skips it. The shapes follow `mini` and `stonePath` in
 * `designs/final/screens.js`.
 *
 * Throws no exceptions.
 *
 * @param pile which stones to draw.
 * @param ground whether to draw a strip of ground under them.
 * @param modifier sets the size of the picture.
 * @param paint the colours, those of a pile on the page unless given.
 */
@Composable
internal fun StonePile(
    pile: Pile,
    ground: Boolean,
    modifier: Modifier = Modifier,
    paint: PilePaint = pagePaint(),
) {
    Canvas(modifier) {
        val unit = 1.dp.toPx()
        val groundTop = size.height - if (ground) GROUND_HEIGHT * unit else 0f
        if (ground) drawRect(paint.ground, Offset(0f, groundTop), Size(size.width, GROUND_HEIGHT * unit))
        // As in the design, the bottom stone sinks a little into the ground.
        val natural = (pile.stones.size * pile.stoneHeight + 1f) * unit
        val scale = minOf(1f, groundTop / natural, size.width / (pile.width * unit))
        if (scale < SMALLEST_SCALE) return@Canvas
        val step = unit * scale
        val top = groundTop - natural * scale
        val left = (size.width - pile.width * step) / 2
        pile.stones.forEachIndexed { index, part ->
            val width = pile.width * part
            val shift = if (part < 0.9f) (if (index % 2 == 1) 5f else -4f) else 0f
            val path = stonePath(width * step, (pile.stoneHeight + 1.5f) * step, seed = index + 3)
            withTransform({
                translate(
                    left = left + ((pile.width - width) / 2 + shift) * step,
                    top = top + index * pile.stoneHeight * step,
                )
            }) {
                drawPath(path, paint.stones[index % paint.stones.size])
                drawPath(path, paint.gap, style = Stroke(1.5f * step))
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
internal fun stonePath(w: Float, h: Float, seed: Int): Path {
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
