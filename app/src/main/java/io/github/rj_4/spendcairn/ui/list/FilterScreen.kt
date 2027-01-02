package io.github.rj_4.spendcairn.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.ui.expense.CategoryBadge
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.expense.label
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Corners of a checkbox. */
private val BoxCorners = RoundedCornerShape(4.dp)

/**
 * The screen that chooses the categories of the list, of which any number can be chosen (LIST-2).
 * None means all. Nothing changes in the list until "Show expenses". The period is chosen in its
 * own panel, and stays, as the search does.
 *
 * Throws no exceptions.
 *
 * @param draft what is chosen now.
 * @param onChange called with the new choice after a tap.
 * @param onShow called when the user taps "Show expenses".
 * @param onClose called when the user taps the cross.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun FilterScreen(
    draft: ExpenseFilter,
    onChange: (ExpenseFilter) -> Unit,
    onShow: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TaxiTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(stringResource(R.string.filter_categories), onClose) {
            TextButton(onClick = { onChange(draft.copy(categories = emptySet())) }) {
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
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
        ) {
            Category.entries.forEach { category ->
                CategoryLine(category, category in draft.categories) { on ->
                    val categories =
                        if (on) draft.categories + category else draft.categories - category
                    onChange(draft.copy(categories = categories))
                }
            }
        }
        FootButton(stringResource(R.string.filter_show), onShow)
    }
}

/**
 * One category with its badge, its name and a checkbox. The whole line is the control. A chosen
 * one is bold, next to the change of its mark.
 *
 * Throws no exceptions.
 *
 * @param category the category.
 * @param checked whether it is chosen.
 * @param onChecked called with the new choice.
 */
@Composable
private fun CategoryLine(category: Category, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val colors = TaxiTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChecked),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.heightIn(min = 52.dp).padding(vertical = 6.dp),
        ) {
            CategoryBadge(category)
            Text(
                text = stringResource(category.label),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                    lineHeight = 1.2.em,
                ),
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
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
        HorizontalDivider(color = colors.line)
    }
}
