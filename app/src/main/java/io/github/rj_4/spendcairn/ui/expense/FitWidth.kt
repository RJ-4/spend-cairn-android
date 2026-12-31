package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** The width that Material's date pickers need for their seven days in a row. */
internal val PICKER_WIDTH = 360.dp

/**
 * Shrinks content that cannot be narrower than a given width, so that all of it fits a narrower
 * window. A phone with the largest display size is 320 dp wide, and there Material's date pickers
 * cut off Saturday and the "OK" button. With enough room nothing changes.
 *
 * Throws no exceptions.
 *
 * @param width the width that the content needs.
 * @return the modifier with the shrinking added.
 */
internal fun Modifier.shrunkToFit(width: Dp): Modifier = layout { measurable, constraints ->
    val needed = width.roundToPx()
    if (constraints.maxWidth >= needed) {
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    } else {
        val scale = constraints.maxWidth / needed.toFloat()
        // Laid out as if there were room, and then drawn smaller. Taps and TalkBack follow.
        val height = if (constraints.hasBoundedHeight) {
            (constraints.maxHeight / scale).toInt()
        } else {
            Constraints.Infinity
        }
        // The minimum too, or content that is lower than a fixed height is centred in it.
        val minHeight = (constraints.minHeight / scale).toInt().coerceAtMost(height)
        val placeable = measurable.measure(Constraints(needed, needed, minHeight, height))
        layout(constraints.maxWidth, (placeable.height * scale).roundToInt()) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}
