package io.github.rj_4.spendcairn.ui.expenseform

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.groupTyped
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.theme.Hind
import io.github.rj_4.spendcairn.ui.theme.Laila
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Above this text size setting, things that sit side by side are stacked, so that no word breaks. */
private const val LARGE_TEXT = 1.5f

/**
 * The small grey text that names a field, `.lbl` in the design.
 *
 * Throws no exceptions.
 *
 * @return the style.
 */
@Composable
internal fun labelStyle(): TextStyle = MaterialTheme.typography.bodyMedium.copy(
    fontSize = 14.sp,
    color = TaxiTheme.colors.mute,
)

/**
 * Shows a rupee sign in front of a typed amount, in Hind, which has the clearer sign, and the
 * commas of Indian grouping (MON-9). Neither is part of the text that the form holds.
 *
 * @property sign how the sign looks.
 * @property empty what to show after the sign while nothing is typed.
 */
internal class Rupees(private val sign: SpanStyle, private val empty: String) : VisualTransformation {
    /**
     * Puts the sign and the commas in, and maps the cursor around them.
     *
     * Throws no exceptions.
     *
     * @param text the typed text.
     * @return the text to show.
     */
    override fun filter(text: AnnotatedString): TransformedText {
        val typed = text.text
        val grouped = groupTyped(typed)
        // Where each typed character is shown. A comma that was added belongs to none.
        val places = grouped.indices.filter { ',' in typed || grouped[it] != ',' }
        val shown = buildAnnotatedString {
            withStyle(sign) { append("₹") }
            append(grouped.ifEmpty { empty })
        }
        val offsets = object : OffsetMapping {
            /**
             * Says where a cursor in the typed text is shown. The sign takes one place in front.
             *
             * Throws no exceptions.
             *
             * @param offset place in the typed text.
             * @return place in the shown text.
             */
            override fun originalToTransformed(offset: Int) =
                if (offset == 0) 1 else places[offset - 1] + 2

            /**
             * Says where a cursor in the shown text is in the typed one.
             *
             * Throws no exceptions.
             *
             * @param offset place in the shown text.
             * @return place in the typed text.
             */
            override fun transformedToOriginal(offset: Int) = places.count { it + 1 < offset }
        }
        return TransformedText(shown, offsets)
    }
}

/**
 * Says what is wrong with the fields above it, with a sign and words, so that the colour is not the
 * only signal. TalkBack reads it when it appears.
 *
 * Throws no exceptions.
 *
 * @param message what is wrong.
 * @param modifier lets the form scroll to the message.
 */
@Composable
internal fun FieldMessage(message: String, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_warning),
            contentDescription = null,
            tint = TaxiTheme.colors.red,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = TaxiTheme.colors.red,
        )
    }
}

/**
 * The large bill amount in the middle of the form. Its name is part of the field, so TalkBack says
 * it.
 *
 * Throws no exceptions.
 *
 * @param value the typed text.
 * @param onChange called with the new text.
 * @param enabled whether it can be changed.
 * @param problem what is wrong with it, or `null`.
 * @param modifier changes the place of the field.
 */
@Composable
internal fun BillField(
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    problem: String?,
    modifier: Modifier = Modifier,
) {
    val colors = TaxiTheme.colors
    val label = stringResource(R.string.bill_amount)
    // Smaller for a long amount, so that all of it is seen. The longest is ₹10,00,00,000.
    val size = when (groupTyped(value).length) {
        in 0..8 -> 52.sp
        in 9..10 -> 44.sp
        else -> 36.sp
    }
    BasicTextField(
        value = value,
        onValueChange = onChange,
        readOnly = !enabled,
        singleLine = true,
        textStyle = TextStyle(
            fontFamily = Laila,
            fontWeight = FontWeight.Bold,
            fontSize = size,
            color = if (problem == null) colors.ink else colors.red,
            textAlign = TextAlign.Center,
            // The design's line is 1.15 em high, and Compose's own line of Laila is 1.55. Only the
            // tight mode makes the one line of a field lower than the font's.
            lineHeight = 1.15.em,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
                mode = LineHeightStyle.Mode.Tight,
            ),
        ),
        visualTransformation = Rupees(
            SpanStyle(fontFamily = Hind, fontWeight = FontWeight.SemiBold, fontSize = 0.92.em),
            empty = "",
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next,
        ),
        cursorBrush = SolidColor(colors.act),
        decorationBox = { field ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = labelStyle())
                field()
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .semantics { if (problem != null) error(problem) },
    )
}

/**
 * The box with the amounts of a shared or discounted expense, `.strip` in the design. Its cells
 * sit side by side in equal widths, with lines between them. A cell whose amount needs more gets
 * it from the others, and if they cannot all be that wide, or with large text, the cells stand
 * below each other. So an amount never breaks inside its number and none is cut off (MON-9).
 *
 * The cells stay the same composables when their places change, so a field keeps the cursor while
 * the amount that is typed in it grows.
 *
 * Throws no exceptions.
 *
 * @param content the cells.
 */
@Composable
internal fun AmountStrip(content: @Composable () -> Unit) {
    val edge = TaxiTheme.colors.edge
    val large = LocalDensity.current.fontScale > LARGE_TEXT
    Layout(
        content = content,
        modifier = Modifier
            .fillMaxWidth()
            .clip(Corners)
            .background(edge)
            .border(1.dp, edge, Corners)
            .padding(1.dp),
    ) { cells, constraints ->
        val line = 1.dp.roundToPx()
        val width = constraints.maxWidth
        val free = width - line * (cells.size - 1)
        // The least width at which no word or amount breaks, and room for the cursor. Names may
        // take two lines.
        val needed = cells.map { it.minIntrinsicWidth(Constraints.Infinity) + 2.dp.roundToPx() }
        val share = free / cells.size
        val spare = (free - needed.sum()) / cells.size
        val widths = when {
            large || spare < 0 -> null
            needed.all { it <= share } -> List(cells.size) { share }
            else -> needed.map { it + spare }
        }
        if (widths == null) {
            val placed = cells.map { it.measure(Constraints.fixedWidth(width)) }
            layout(width, placed.sumOf { it.height } + line * (cells.size - 1)) {
                var y = 0
                placed.forEach {
                    it.placeRelative(0, y)
                    y += it.height + line
                }
            }
        } else {
            val height = cells.indices.maxOf { cells[it].minIntrinsicHeight(widths[it]) }
            val placed = cells.mapIndexed { index, cell ->
                // The last one takes the pixels that the division left over.
                val rest = if (index == cells.lastIndex) free - widths.sum() else 0
                cell.measure(Constraints.fixed(widths[index] + rest, height))
            }
            layout(width, height) {
                var x = 0
                placed.forEach {
                    it.placeRelative(x, 0)
                    x += it.width + line
                }
            }
        }
    }
}

/**
 * A cell of the strip in which an amount is typed. A line at its bottom shows that it can be
 * changed, and a red frame that it is wrong.
 *
 * Throws no exceptions.
 *
 * @param label name of the amount.
 * @param value the typed text.
 * @param onChange called with the new text.
 * @param enabled whether it can be changed.
 * @param problem what is wrong with it, or `null`. The words are shown below the strip.
 * @param modifier gives the cell its place in the strip.
 * @param empty what to show while nothing is typed.
 */
@Composable
internal fun AmountCell(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    problem: String?,
    modifier: Modifier = Modifier,
    empty: String = "",
) {
    val colors = TaxiTheme.colors
    val bad = problem != null
    val color = if (bad) colors.red else colors.ink
    BasicTextField(
        value = value,
        onValueChange = onChange,
        readOnly = !enabled,
        singleLine = true,
        textStyle = TextStyle(
            fontFamily = Hind,
            fontWeight = FontWeight.SemiBold,
            fontSize = 19.sp,
            color = color,
        ),
        visualTransformation = Rupees(SpanStyle(), empty),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next,
        ),
        cursorBrush = SolidColor(colors.act),
        decorationBox = { field ->
            Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 5.dp, bottom = 4.dp)) {
                val style = labelStyle().copy(fontSize = 13.sp)
                Text(label, style = if (bad) style.copy(color = colors.red) else style)
                field()
            }
        },
        modifier = modifier
            .background(colors.bg)
            .then(
                if (bad) {
                    Modifier.border(2.dp, colors.red, Corners)
                } else {
                    Modifier.bottomLine(colors.edge, 3f)
                },
            )
            .semantics { if (problem != null) error(problem) },
    )
}

/**
 * The cell of the strip with what the amounts come to. It cannot be changed.
 *
 * Throws no exceptions.
 *
 * @param label name of the amount.
 * @param value the amount, formatted.
 * @param modifier gives the cell its place in the strip.
 */
@Composable
internal fun ResultCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(TaxiTheme.colors.soft)
            .semantics(mergeDescendants = true) {}
            .padding(start = 10.dp, end = 10.dp, top = 5.dp, bottom = 4.dp),
    ) {
        Text(label, style = labelStyle().copy(fontSize = 13.sp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = TaxiTheme.colors.ink,
        )
    }
}

/**
 * Buttons side by side of which one is chosen, `.seg` in the design. The chosen one is filled and
 * its text is heavier, and TalkBack says that it is selected.
 *
 * Throws no exceptions.
 *
 * @param options the texts, in order.
 * @param selected index of the chosen one.
 * @param onChoose called with the index of a tapped one.
 * @param enabled whether another one can be chosen.
 * @param weights width of each column compared with the others. A row with fewer options than
 *   columns shares its width among them. With large text there are at most 2 equal columns.
 * @param icons icon of an option, by its index.
 */
@Composable
internal fun Choices(
    options: List<String>,
    selected: Int,
    onChoose: (Int) -> Unit,
    enabled: Boolean,
    weights: List<Float>,
    icons: Map<Int, Int> = emptyMap(),
) {
    val edge = TaxiTheme.colors.edge
    val large = LocalDensity.current.fontScale > LARGE_TEXT
    val widths = if (large) List(minOf(2, weights.size)) { 1f } else weights
    Column(
        verticalArrangement = Arrangement.spacedBy(1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(Corners)
            .background(edge)
            .border(1.dp, edge, Corners)
            .padding(1.dp)
            .selectableGroup(),
    ) {
        options.indices.chunked(widths.size).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            ) {
                row.forEachIndexed { column, index ->
                    Choice(
                        text = options[index],
                        selected = index == selected,
                        onClick = { onChoose(index) },
                        enabled = enabled,
                        icon = icons[index],
                        modifier = Modifier.weight(widths[column]).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

/**
 * One button of [Choices].
 *
 * Throws no exceptions.
 *
 * @param text what it stands for.
 * @param selected whether it is the chosen one.
 * @param onClick called when the user taps it.
 * @param enabled whether it can be tapped.
 * @param icon icon before the text, or `null`.
 * @param modifier gives the button its place.
 */
@Composable
private fun Choice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    @DrawableRes icon: Int?,
    modifier: Modifier,
) {
    val colors = TaxiTheme.colors
    val color = if (selected) colors.on else colors.ink
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(if (selected) colors.act else colors.bg)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            // The design has 44. Android asks for 48 to tap.
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 1.15.em,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = color,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * A field for words, with its name above and a line below, `.fld` in the design.
 *
 * Throws no exceptions.
 *
 * @param label name of the field.
 * @param value the typed text.
 * @param onChange called with the new text.
 * @param enabled whether it can be changed.
 * @param problem what is wrong with it, or `null`. The words are shown below the field.
 * @param oneLine whether it takes no line breaks.
 * @param placeholder what to show while it is empty, or `null`.
 */
@Composable
internal fun LineField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    problem: String?,
    oneLine: Boolean,
    placeholder: String? = null,
) {
    val colors = TaxiTheme.colors
    val style = MaterialTheme.typography.bodyLarge
    BasicTextField(
        value = value,
        onValueChange = onChange,
        readOnly = !enabled,
        singleLine = oneLine,
        textStyle = style.copy(color = colors.ink),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (oneLine) ImeAction.Done else ImeAction.Default,
        ),
        cursorBrush = SolidColor(colors.act),
        decorationBox = { field ->
            Column(Modifier.padding(top = 10.dp, bottom = 4.dp)) {
                Text(label, style = labelStyle())
                Box(Modifier.fillMaxWidth()) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = style, color = colors.mute)
                    }
                    field()
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .bottomLine(if (problem == null) colors.line else colors.red, 1f)
            .semantics { if (problem != null) error(problem) },
    )
}

/**
 * Draws a line along the bottom, behind the content.
 *
 * Throws no exceptions.
 *
 * @param color colour of the line.
 * @param thickness its thickness in dp.
 * @return the modifier with the line.
 */
internal fun Modifier.bottomLine(color: Color, thickness: Float): Modifier = drawBehind {
    val height = thickness.dp.toPx()
    drawRect(color, Offset(0f, size.height - height), Size(size.width, height))
}
