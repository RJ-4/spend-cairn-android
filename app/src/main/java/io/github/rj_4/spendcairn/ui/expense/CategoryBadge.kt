package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** How much of the stone colour is in a badge's background, as `.bdg` in the design. */
private const val TONE_PART = 0.38f

/** The uneven round shape of a badge, with the corner sizes of `.bdg` in `app.css`. */
private object Pebble : Shape {
    /**
     * Outlines the pebble. Corners that do not fit are made smaller, as a browser does.
     *
     * Throws no exceptions.
     *
     * @param size size of the badge in pixels.
     * @param layoutDirection ignored, because the shape is not mirrored.
     * @param density turns the design's sizes into pixels.
     * @return the outline.
     */
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        with(density) {
            Outline.Rounded(
                RoundRect(
                    rect = size.toRect(),
                    topLeft = CornerRadius(20.dp.toPx(), 18.dp.toPx()),
                    topRight = CornerRadius(17.dp.toPx(), 20.dp.toPx()),
                    bottomRight = CornerRadius(21.dp.toPx(), 16.dp.toPx()),
                    bottomLeft = CornerRadius(16.dp.toPx(), 21.dp.toPx()),
                ),
            )
        }
}

/**
 * The pebble with a category's icon, on a light mix of its stone colour.
 *
 * It is decoration: TalkBack skips it. Always write the category's name ([label]) next to it, so
 * that neither the colour nor the icon is the only signal.
 *
 * Throws no exceptions.
 *
 * @param category the category.
 * @param modifier changes the place of the badge.
 */
@Composable
internal fun CategoryBadge(category: Category, modifier: Modifier = Modifier) {
    val colors = TaxiTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(38.dp)
            // Mixed as `color-mix` of CSS does. Compose's `lerp` would mix in another colour space.
            .background(category.tone(colors).copy(alpha = TONE_PART).compositeOver(colors.bg), Pebble),
    ) {
        Icon(
            painter = painterResource(category.icon),
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * The pebble of an expense that is ticked for a collection, in place of its category's badge. It is
 * decoration: the row says that it is checked, and its category in words.
 *
 * Throws no exceptions.
 */
@Composable
internal fun TickBadge() {
    val colors = TaxiTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(38.dp).background(colors.act, Pebble),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = colors.on,
            modifier = Modifier.size(22.dp),
        )
    }
}
