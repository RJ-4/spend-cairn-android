package io.github.rj_4.spendcairn.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.CategoryAmount
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.icon
import io.github.rj_4.spendcairn.ui.expense.label
import io.github.rj_4.spendcairn.ui.expense.tone
import io.github.rj_4.spendcairn.ui.session.stonePath
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

// The sizes of `pile` in `designs/final/screens.js` and of `.pile` in `app.css`. The design's rows
// are 40 dp high. Here they are 48 dp, so that a finger finds each one.
private val PILE_WIDTH = 196.dp
private val NARROWEST_PILE = 72.dp
private val NARROWEST_STONE = 30.dp
private val ROW = 48.dp
private val BOTTOM_ROW = 54.dp
private val START = 16.dp
private val GAP = 14.dp
private val END = 12.dp

/**
 * One stone for each category, largest at the bottom, on a strip of ground, with its name and
 * amount beside it (HOME-4). A tap anywhere on the row of a stone chooses its category (HOME-5).
 * TalkBack reads the name and the amount, and the stone's colour says nothing that the words do
 * not. It reads the rows in the server's order, largest first, so from the bottom up.
 *
 * Throws no exceptions.
 *
 * @param categories the server's categories, largest first. None shows nothing.
 * @param onCategory called with the category that the user taps, or `null` if a tap does nothing,
 *   as on the screen of a collection. TalkBack then reads each row as plain text.
 */
@Composable
internal fun CategoryPile(categories: List<CategoryAmount>, onCategory: ((Category) -> Unit)?) {
    if (categories.isEmpty()) return
    val colors = TaxiTheme.colors
    // Hind is tall. Material only lets a line be higher than the font, so without this mode the
    // two lines would stand further apart than in the design.
    val close = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both,
        mode = LineHeightStyle.Mode.Tight,
    )
    val nameStyle = MaterialTheme.typography.bodySmall
        .copy(fontSize = 13.sp, lineHeight = 1.2.em, lineHeightStyle = close)
    val amountStyle = MaterialTheme.typography.labelLarge.copy(lineHeightStyle = close)
    val names = categories.map { stringResource(it.category.label) }
    val amounts = categories.map { formatAmount(it.amount) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // The words get the width they need, and the stones the rest. A fixed share would break a
        // large amount between its digits, or a long name with large text.
        val measurer = rememberTextMeasurer()
        val widest = with(LocalDensity.current) {
            val widestName = names.maxOf { measurer.measure(it, nameStyle).size.width }
            val widestAmount = amounts.maxOf { measurer.measure(it, amountStyle).size.width }
            maxOf(widestName, widestAmount).toDp() + 1.dp
        }
        val pileWidth = (maxWidth - START - GAP - END - widest).coerceIn(NARROWEST_PILE, PILE_WIDTH)
        val largest = categories.first().amount
        // A group of its own, so that the rows' order for TalkBack is only among themselves.
        Column(Modifier.padding(top = 14.dp).semantics { isTraversalGroup = true }) {
            // The server sends the largest first, and it lies at the bottom.
            val last = categories.lastIndex
            for (row in 0..last) {
                val index = last - row
                val category = categories[index].category
                Stone(
                    name = names[index],
                    amount = amounts[index],
                    nameStyle = nameStyle,
                    amountStyle = amountStyle,
                    category = category,
                    pileWidth = pileWidth,
                    part = stonePart(categories[index].amount, largest),
                    rowHeight = if (row >= last - 1) BOTTOM_ROW else ROW,
                    place = row,
                    order = index,
                    onClick = onCategory?.let { { it(category) } },
                )
            }
            Box(Modifier.fillMaxWidth().height(14.dp).background(colors.gr))
        }
    }
}

/**
 * The row of one category: its stone and its words.
 *
 * Throws no exceptions.
 *
 * @param name the category's name.
 * @param amount its total, as text.
 * @param nameStyle how the name is written.
 * @param amountStyle how the amount is written.
 * @param category the category, which picks the colour.
 * @param pileWidth width of the column of stones.
 * @param part width of the stone as a part of [pileWidth].
 * @param rowHeight least height of the row.
 * @param place how many rows are above this one, which picks the shape and the shift to a side.
 * @param order when TalkBack reads the row: 0 first.
 * @param onClick called when the user taps the row, or `null` if it is not a button.
 */
@Composable
private fun Stone(
    name: String,
    amount: String,
    nameStyle: TextStyle,
    amountStyle: TextStyle,
    category: Category,
    pileWidth: Dp,
    part: Float,
    rowHeight: Dp,
    place: Int,
    order: Int,
    onClick: (() -> Unit)?,
) {
    val colors = TaxiTheme.colors
    val tone = category.tone(colors)
    // The design has no Insurance. Its stone has the shield of the category.
    val shield = if (category == Category.INSURANCE) painterResource(category.icon) else null
    val tap = if (onClick == null) {
        // Without a button around them, the name and the amount would be read apart.
        Modifier.semantics(mergeDescendants = true) {}
    } else {
        Modifier.clickable(
            onClickLabel = stringResource(R.string.home_show_category),
            role = Role.Button,
            onClick = onClick,
        )
    }
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .then(tap)
            .semantics { traversalIndex = order.toFloat() }
            .drawBehind {
                val full = pileWidth.toPx()
                val width = maxOf(NARROWEST_STONE.toPx(), part * full)
                val shift = if (width > full * 180 / 196) 0 else (place * 29 % 11) - 5
                val left = START.toPx() + (full - width) / 2 + shift.dp.toPx()
                // A little higher than the row, so that the stones rest on each other.
                val height = size.height + 1.5.dp.toPx()
                val path = stonePath(width, height, seed = place + 2)
                translate(left = left) {
                    drawPath(path, tone)
                    drawPath(path, colors.bg, style = Stroke(1.5.dp.toPx()))
                    if (shield != null) {
                        val side = 18.dp.toPx()
                        translate(left = (width - side) / 2, top = (height - side) / 2) {
                            with(shield) {
                                draw(Size(side, side), colorFilter = ColorFilter.tint(colors.ondg))
                            }
                        }
                    }
                }
            }
            .heightIn(min = rowHeight)
            .padding(start = START + pileWidth + GAP, end = END),
    ) {
        Column(verticalArrangement = Arrangement.Center) {
            Text(text = name, style = nameStyle, color = colors.mute)
            // With very large text and a very large amount there may still not be room. It then
            // becomes smaller instead of breaking between its digits.
            BasicText(
                text = amount,
                style = amountStyle.copy(color = colors.ink),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 10.sp,
                    maxFontSize = amountStyle.fontSize,
                    stepSize = 1.sp,
                ),
            )
        }
    }
}
