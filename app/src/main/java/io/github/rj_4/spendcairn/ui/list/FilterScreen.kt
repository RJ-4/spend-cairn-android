package io.github.rj_4.spendcairn.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ListPeriod
import io.github.rj_4.spendcairn.ui.expense.label
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Corners of a checkbox. */
private val BoxCorners = RoundedCornerShape(4.dp)

/**
 * The screen that chooses the period and the categories, as `filter.png` in the design. Nothing
 * changes in the list until "Show expenses".
 *
 * The two columns go under each other for large text, so that no word is broken.
 *
 * Throws no exceptions.
 *
 * @param draft what is chosen now.
 * @param onChange called with the new choice after a tap.
 * @param onChooseDates called when the user taps "Custom dates".
 * @param onShow called when the user taps "Show expenses".
 * @param onClose called when the user taps the cross.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun FilterScreen(
    draft: ExpenseFilter,
    onChange: (ExpenseFilter) -> Unit,
    onChooseDates: () -> Unit,
    onShow: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TaxiTheme.colors
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    Column(
        modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(stringResource(R.string.filter_title), onClose) {
            TextButton(onClick = { onChange(ExpenseFilter()) }) {
                Text(
                    text = stringResource(R.string.filter_clear),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline,
                    ),
                    color = colors.ink,
                )
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val room = maxHeight
            val scroll = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
            if (largeText) {
                Column(scroll) {
                    Periods(draft, onChange, onChooseDates)
                    Categories(draft, onChange)
                }
            } else {
                Box(scroll) {
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Column(Modifier.weight(1f).heightIn(min = room).padding(end = 14.dp)) {
                            Periods(draft, onChange, onChooseDates)
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight().background(colors.rule))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Categories(draft, onChange)
                        }
                    }
                }
            }
        }
        Text(
            text = summary(draft),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = colors.mute,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp),
        )
        FootButton(stringResource(R.string.filter_show), onShow)
    }
}

/**
 * The top of the filter screen and of the date picker: a cross, a heading and maybe an action.
 *
 * Throws no exceptions.
 *
 * @param title the heading.
 * @param onClose called when the user taps the cross.
 * @param action what stands at the right.
 */
@Composable
internal fun ScreenHeader(title: String, onClose: () -> Unit, action: @Composable () -> Unit = {}) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 6.dp),
    ) {
        IconButton(onClick = onClose) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.filter_close),
                tint = colors.ink,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 1.2.em),
            color = colors.ink,
            modifier = Modifier.weight(1f).padding(start = 2.dp).semantics { heading() },
        )
        action()
    }
}

/**
 * The periods, of which one is chosen (LIST-1).
 *
 * Throws no exceptions.
 *
 * @param draft what is chosen now.
 * @param onChange called with the new choice.
 * @param onChooseDates called for "Custom dates", which needs two dates first.
 */
@Composable
private fun Periods(
    draft: ExpenseFilter,
    onChange: (ExpenseFilter) -> Unit,
    onChooseDates: () -> Unit,
) {
    Column(Modifier.selectableGroup()) {
        SectionTitle(stringResource(R.string.filter_period))
        ListPeriod.entries.forEach { period ->
            val selected = draft.period == period
            val choose = {
                if (period == ListPeriod.CUSTOM) {
                    onChooseDates()
                } else {
                    onChange(ExpenseFilter(period, draft.categories))
                }
            }
            Option(
                text = stringResource(period.label),
                chosen = selected,
                modifier = Modifier.selectable(selected, role = Role.RadioButton, onClick = choose),
            ) {
                // A ring when not chosen, and a thick ring with a dot-sized hole when chosen.
                Box(
                    Modifier.size(20.dp).border(
                        width = if (selected) 6.dp else 2.dp,
                        color = if (selected) TaxiTheme.colors.act else TaxiTheme.colors.edge,
                        shape = CircleShape,
                    ),
                )
            }
        }
    }
}

/**
 * The categories, of which any number can be chosen (LIST-2). None means all.
 *
 * Throws no exceptions.
 *
 * @param draft what is chosen now.
 * @param onChange called with the new choice.
 */
@Composable
private fun Categories(draft: ExpenseFilter, onChange: (ExpenseFilter) -> Unit) {
    val colors = TaxiTheme.colors
    Column {
        SectionTitle(stringResource(R.string.filter_categories))
        Category.entries.forEach { category ->
            val checked = category in draft.categories
            Option(
                text = stringResource(category.label),
                chosen = checked,
                modifier = Modifier.toggleable(checked, role = Role.Checkbox) { on ->
                    val categories =
                        if (on) draft.categories + category else draft.categories - category
                    onChange(draft.copy(categories = categories))
                },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = if (checked) {
                        Modifier.size(20.dp).background(colors.act, BoxCorners)
                    } else {
                        Modifier.size(20.dp).border(2.dp, colors.edge, BoxCorners)
                    },
                ) {
                    if (checked) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = colors.on,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The heading of a column.
 *
 * Throws no exceptions.
 *
 * @param text the heading.
 */
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp),
        color = TaxiTheme.colors.ink,
        modifier = Modifier.padding(top = 4.dp).semantics { heading() },
    )
}

/**
 * One line that can be chosen. A chosen one is bold, next to the change of its mark.
 *
 * Throws no exceptions.
 *
 * @param text its name.
 * @param chosen whether it is chosen.
 * @param modifier makes the whole line the control.
 * @param mark the radio button or checkbox, only a drawing.
 */
@Composable
private fun Option(text: String, chosen: Boolean, modifier: Modifier, mark: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.heightIn(min = 47.dp).padding(vertical = 4.dp),
        ) {
            mark()
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                    lineHeight = 1.2.em,
                ),
                color = TaxiTheme.colors.ink,
            )
        }
        HorizontalDivider(color = TaxiTheme.colors.line)
    }
}

/**
 * The line over "Show expenses": the chosen categories, and custom dates. The days of the other
 * periods are the server's to work out, so they are not written.
 *
 * Throws no exceptions.
 *
 * @param draft what is chosen.
 * @return the line.
 */
@Composable
private fun summary(draft: ExpenseFilter): String {
    val names = draft.categories.sorted().map { stringResource(it.label) }
    val categories =
        if (names.isEmpty()) stringResource(R.string.list_all_categories) else names.joinToString()
    val from = draft.from
    val to = draft.to
    return if (from != null && to != null) "$categories, ${datesText(from, to)}" else categories
}
