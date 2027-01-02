package io.github.rj_4.spendcairn.ui.expenseform

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.expense.WHOLE_DATE
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.time.Clock

/**
 * The screen of a stored expense, connected to its ViewModel: the form, and what is asked or said
 * over it. It takes the back button, so that a closed screen leaves nothing behind.
 *
 * Throws no exceptions.
 *
 * @param id ID of the expense.
 * @param expenses where the expense is stored.
 * @param collections the user's collections, for the panel that ticks them.
 * @param drafts saved state that keeps what was changed when Android ends the process.
 * @param onClose called when the expense is saved, deleted or gone, or the user closes the screen.
 * @param modifier changes the size or place of the screen.
 * @param clock gives the current moment. Tests replace it.
 */
@Composable
internal fun EditExpenseRoute(
    id: String,
    expenses: ExpenseRepository,
    collections: CollectionRepository,
    drafts: SavedStateHandle,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    clock: Clock = Clock.systemUTC(),
) {
    val edit = viewModel { EditExpenseViewModel(id, expenses, collections, drafts, clock) }
    // Back is taken also while the screen cannot close, so that nothing else closes it then.
    val close = { if (edit.discard()) onClose() }
    BackHandler(onBack = close)
    LifecycleResumeEffect(edit) {
        edit.refreshToday()
        onPauseOrDispose {}
    }
    when (val state = edit.state) {
        EditState.Loading -> WithoutExpense(close, modifier) {
            Spinner(Modifier.fillMaxWidth().padding(top = 96.dp))
        }
        is EditState.NotLoaded -> WithoutExpense(close, modifier) {
            LoadFailed(state.failure, edit::load)
        }
        is EditState.Open -> {
            // The latest version, shown after a conflict, starts at the top.
            val scroll = rememberSaveable(state.filledFrom, saver = ScrollState.Saver) {
                ScrollState(0)
            }
            ExpenseFormScreen(
                state = state.form,
                picker = edit.picker,
                onChange = edit::change,
                onSave = edit::save,
                onClose = close,
                onYesterday = edit::chooseYesterday,
                onPickDate = edit::refreshToday,
                modifier = modifier,
                onDelete = edit::askToDelete,
                scroll = scroll,
            )
            when (val dialog = state.dialog) {
                null -> Unit
                is EditDialog.ConfirmDelete ->
                    DeleteDialog(state.original, dialog, edit::delete, edit::keepExpense)
                is EditDialog.ChangedElsewhere -> ChangedDialog(edit::showLatest)
                EditDialog.DeletedElsewhere -> GoneDialog(close)
            }
        }
        EditState.Done -> LaunchedEffect(Unit) { onClose() }
    }
}

/**
 * The screen while there is no expense to show: its top and, below, what is said in its place.
 *
 * Throws no exceptions.
 *
 * @param onClose called when the user taps the arrow.
 * @param modifier changes the size or place of the screen.
 * @param content what stands below the top.
 */
@Composable
private fun WithoutExpense(
    onClose: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(stringResource(R.string.edit_expense), onClose, back = true)
        Column(Modifier.verticalScroll(rememberScrollState())) { content() }
    }
}

/**
 * The question before an expense is deleted, as `del.png` in the design: yellow with black text,
 * never red (EXP-8). It names the stored expense. After a failed try it says why, and offers
 * Retry (APP-3).
 *
 * Throws no exceptions.
 *
 * @param expense the expense that would be deleted.
 * @param asked whether the delete is running, or why the last one failed.
 * @param onDelete called when the user confirms.
 * @param onKeep called when the user keeps the expense.
 */
@Composable
private fun DeleteDialog(
    expense: Expense,
    asked: EditDialog.ConfirmDelete,
    onDelete: () -> Unit,
    onKeep: () -> Unit,
) {
    val colors = TaxiTheme.colors
    Slip(
        title = stringResource(R.string.delete_title),
        stripe = colors.dg,
        onDismiss = onKeep,
    ) {
        SlipText(
            stringResource(
                R.string.delete_text,
                expense.description,
                formatAmount(expense.billAmount),
                // With spaces that no line breaks at, so that the date stays together.
                WHOLE_DATE.format(expense.date).replace(' ', '\u00A0'),
            ),
        )
        asked.failure?.let { DeleteProblem(it) }
        Button(
            onClick = onDelete,
            enabled = !asked.deleting,
            shape = Corners,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.dg,
                contentColor = colors.ondg,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) {
            ButtonText(
                stringResource(
                    when {
                        asked.deleting -> R.string.deleting
                        asked.failure != null -> R.string.retry
                        else -> R.string.delete_confirm
                    },
                ),
            )
        }
        Button(
            onClick = onKeep,
            enabled = !asked.deleting,
            shape = Corners,
            border = BorderStroke(1.5.dp, colors.edge),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = colors.ink,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = colors.mute,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) { ButtonText(stringResource(R.string.delete_keep)) }
    }
}

/**
 * Says why the expense is not deleted, with a sign and words. It is not red, as nothing in the
 * delete question is. TalkBack reads it when it appears.
 *
 * Throws no exceptions.
 *
 * @param failure why the delete did not work.
 */
@Composable
internal fun DeleteProblem(failure: ApiFailure) {
    val colors = TaxiTheme.colors
    val offline = failure == ApiFailure.NoConnection
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(
            painter = painterResource(if (offline) R.drawable.ic_offline else R.drawable.ic_warning),
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(
                when (failure) {
                    ApiFailure.NoConnection -> R.string.not_deleted_offline
                    is ApiFailure.RateLimited -> R.string.not_deleted_too_many
                    else -> R.string.not_deleted_other
                },
            ),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ink,
        )
    }
}

/**
 * Says that the expense was changed elsewhere and the changes are not saved, as `conflict.png` in
 * the design (EXP-7). Its one button shows the latest version, and so does Back.
 *
 * Throws no exceptions.
 *
 * @param onShowLatest called when the user taps the button.
 */
@Composable
private fun ChangedDialog(onShowLatest: () -> Unit) {
    Slip(
        title = stringResource(R.string.changed_title),
        stripe = TaxiTheme.colors.act,
        onDismiss = onShowLatest,
    ) {
        SlipText(stringResource(R.string.changed_text))
        MainButton(stringResource(R.string.changed_show), onShowLatest)
    }
}

/**
 * Says that the changes cannot be saved, because the expense was deleted elsewhere. The design has
 * no picture of it, so it looks like [ChangedDialog].
 *
 * Throws no exceptions.
 *
 * @param onClose called when the user taps the button or Back.
 */
@Composable
private fun GoneDialog(onClose: () -> Unit) {
    Slip(
        title = stringResource(R.string.gone_title),
        stripe = TaxiTheme.colors.act,
        onDismiss = onClose,
    ) {
        SlipText(stringResource(R.string.gone_text))
        MainButton(stringResource(R.string.gone_close), onClose)
    }
}

/**
 * A question or a message over the screen, `.slip` in the design: a box with a stripe at its top.
 * A tap beside it does nothing, so that nothing is answered by accident. TalkBack reads the
 * heading when it appears, and the box scrolls with large text.
 *
 * Throws no exceptions.
 *
 * @param title the heading.
 * @param stripe colour of the stripe.
 * @param onDismiss called for the back button.
 * @param content the words and buttons.
 */
@Composable
internal fun Slip(
    title: String,
    stripe: Color,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = TaxiTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .padding(horizontal = 22.dp, vertical = 24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .clip(Corners)
                .background(colors.bg)
                .drawBehind { drawRect(stripe, size = Size(size.width, 8.dp.toPx())) }
                .semantics { paneTitle = title }
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 18.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 23.sp,
                    lineHeight = 1.25.em,
                    lineBreak = LineBreak.Heading,
                ),
                color = colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

/**
 * The words of a [Slip].
 *
 * Throws no exceptions.
 *
 * @param text the words.
 */
@Composable
internal fun SlipText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
        color = TaxiTheme.colors.ink,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

/**
 * The main button of a [Slip], black in light mode and yellow in dark mode.
 *
 * Throws no exceptions.
 *
 * @param text what it does.
 * @param onClick called when the user taps it.
 */
@Composable
private fun MainButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = Corners,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
    ) { ButtonText(text) }
}

/**
 * The words on a button of a [Slip].
 *
 * Throws no exceptions.
 *
 * @param text the words.
 */
@Composable
internal fun ButtonText(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}
