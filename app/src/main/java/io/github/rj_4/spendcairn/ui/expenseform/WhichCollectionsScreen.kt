package io.github.rj_4.spendcairn.ui.expenseform

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.CollectionRef
import io.github.rj_4.spendcairn.data.CollectionRow
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The panel from the bottom that ticks the collections of an expense and creates one (COL-12).
 * A tick counts at once, as part of the form, and nothing is stored before the expense is saved.
 *
 * Throws no exceptions.
 *
 * @param picker what the panel shows and does.
 * @param ticked IDs of the ticked collections.
 * @param onToggle called when the user ticks a collection or takes the tick away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WhichCollections(
    picker: CollectionPicker,
    ticked: List<String>,
    onToggle: (CollectionRef) -> Unit,
) {
    val state = picker.state
    val colors = TaxiTheme.colors
    ModalBottomSheet(
        onDismissRequest = picker::close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.bg,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.form_which_collections),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                color = colors.ink,
                modifier = Modifier.padding(horizontal = 18.dp).semantics { heading() },
            )
            val all = state.collections
            val failure = state.loadFailure
            if (failure != null) {
                LoadFailed(failure, picker::retry)
            } else if (all == null) {
                Spinner(Modifier.fillMaxWidth().padding(vertical = 24.dp))
            } else {
                all.forEach { row ->
                    TickRow(row, row.id in ticked) { onToggle(CollectionRef(row.id, row.name)) }
                }
            }
            val new = state.new
            if (new == null) {
                FootButton(
                    text = stringResource(R.string.form_new_collection),
                    onClick = picker::startNew,
                    outlined = true,
                    icon = R.drawable.ic_plus,
                )
                FootButton(stringResource(R.string.form_collections_done), picker::close)
            } else {
                NameField(picker, new.text)
                FootButton(
                    text = stringResource(
                        if (state.creating) R.string.form_collection_creating
                        else R.string.form_collection_create,
                    ),
                    onClick = picker::create,
                    enabled = !state.creating && new.text.isNotBlank(),
                )
                FootButton(
                    text = stringResource(R.string.form_collection_cancel),
                    onClick = picker::cancelNew,
                    enabled = !state.creating,
                    outlined = true,
                )
            }
        }
    }
}

/**
 * The field for the name of a new collection, with what is wrong with it. It takes the cursor
 * when it appears.
 *
 * Throws no exceptions.
 *
 * @param picker what the panel shows and does.
 * @param text the typed name.
 */
@Composable
private fun NameField(picker: CollectionPicker, text: String) {
    val problem = picker.state.problem?.words()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.padding(horizontal = 18.dp)) {
        Box(Modifier.focusRequester(focus)) {
            LineField(
                label = stringResource(R.string.form_collection_name),
                value = text,
                onChange = picker::type,
                enabled = !picker.state.creating,
                problem = problem,
                oneLine = true,
            )
        }
        if (problem != null) FieldMessage(problem)
    }
}

/**
 * One collection with its number of expenses and a box that says whether it is ticked.
 *
 * Throws no exceptions.
 *
 * @param row the collection.
 * @param ticked whether the expense is to be in it.
 * @param onToggle called when the user taps the line.
 */
@Composable
private fun TickRow(row: CollectionRow, ticked: Boolean, onToggle: () -> Unit) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(ticked, role = Role.Checkbox) { onToggle() }
            .padding(horizontal = 18.dp)
            .bottomLine(colors.line, 1f)
            .heightIn(min = 54.dp)
            .padding(vertical = 6.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.name, style = MaterialTheme.typography.bodyLarge, color = colors.ink)
            Text(
                text = if (row.expenseCount == 0) {
                    stringResource(R.string.form_collection_empty)
                } else {
                    pluralStringResource(
                        R.plurals.form_collection_expenses,
                        row.expenseCount,
                        row.expenseCount,
                    )
                },
                style = labelStyle(),
            )
        }
        val shape = RoundedCornerShape(5.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .clip(shape)
                .background(if (ticked) colors.ink else colors.bg)
                .border(BorderStroke(1.5.dp, if (ticked) colors.ink else colors.edge), shape),
        ) {
            if (ticked) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = colors.bg,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * What the panel says about a name that was not accepted.
 *
 * Throws no exceptions.
 *
 * @return the message.
 */
@Composable
private fun NameProblem.words(): String = when (this) {
    NameProblem.TooLong -> stringResource(R.string.form_collection_too_long)
    is NameProblem.Used -> stringResource(R.string.form_collection_used, name)
    NameProblem.Limit -> stringResource(R.string.form_collection_limit)
    is NameProblem.Server -> message
    NameProblem.NoConnection -> stringResource(R.string.form_collection_offline)
    NameProblem.Other -> stringResource(R.string.form_collection_failed)
}
