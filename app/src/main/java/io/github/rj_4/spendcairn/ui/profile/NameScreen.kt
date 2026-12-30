package io.github.rj_4.spendcairn.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.expenseform.FieldMessage
import io.github.rj_4.spendcairn.ui.expenseform.LineField
import io.github.rj_4.spendcairn.ui.expenseform.ProblemBanner
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * Changes the display name (PROF-1). It is not drawn in the design, so it follows the expense
 * form: the field scrolls, and "Save name" stays at the bottom, above the keyboard.
 *
 * Throws no exceptions.
 *
 * @param edit the typed name, and what became of the last "Save".
 * @param onType called when the user types.
 * @param onSave called when the user taps "Save name" or "Retry".
 * @param onClose called when the user taps the arrow back. It cannot while the name is sent.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun NameScreen(
    edit: NameEdit,
    onType: (String) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    val problem = edit.problem
    val message = when (problem) {
        NameProblem.Missing -> stringResource(R.string.profile_name_missing)
        NameProblem.TooLong -> stringResource(R.string.profile_name_too_long)
        is NameProblem.Refused -> problem.message
        is NameProblem.NotSaved, null -> null
    }
    val notSaved = problem as? NameProblem.NotSaved
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        ScreenHeader(
            title = stringResource(R.string.profile_change_name),
            onClose = onClose,
            enabled = !edit.saving,
            back = true,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
        ) {
            LineField(
                label = stringResource(R.string.profile_display_name),
                value = edit.name,
                onChange = onType,
                enabled = !edit.saving,
                problem = message,
                oneLine = true,
            )
            if (message != null) {
                FieldMessage(message)
            } else {
                Text(
                    text = stringResource(R.string.profile_name_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TaxiTheme.colors.mute,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        notSaved?.let { ProblemBanner(it.problem) }
        FootButton(
            text = stringResource(
                when {
                    edit.saving -> R.string.saving
                    notSaved != null -> R.string.retry
                    else -> R.string.profile_save_name
                },
            ),
            onClick = {
                // The keyboard goes, so that the messages can be seen.
                focus.clearFocus()
                onSave()
            },
            enabled = !edit.saving,
        )
    }
}
