package io.github.rj_4.spendcairn.ui.collection

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.expenseform.ButtonText
import io.github.rj_4.spendcairn.ui.expenseform.DeleteProblem
import io.github.rj_4.spendcairn.ui.expenseform.Slip
import io.github.rj_4.spendcairn.ui.expenseform.SlipText
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.session.ErrorMessage
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.session.stonePath
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Where each stone of [StonesToCome] starts and how wide it is, in dp, from the top. */
private val STONES = listOf(59 to 65, 52 to 95, 28 to 125, 22 to 156, 0 to 190)

/**
 * The screen that creates a collection (COL-1): one stone on the ground, the question, the name
 * and the button.
 *
 * Throws no exceptions.
 *
 * @param state the name and what came of the last try.
 * @param onType called with the new text of the field.
 * @param onSave called for the button and the keyboard's Done key.
 * @param onClose called when the user taps the cross.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun NewCollectionScreen(
    state: NewCollectionState,
    onType: (String) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TaxiTheme.colors
    NameFrame(modifier) {
        ScreenHeader("", onClose, enabled = !state.saving)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        ) {
            // With large text the room is for the name and what is said about it.
            if (LocalDensity.current.fontScale < LARGE_TEXT) StonesToCome()
            Box(Modifier.fillMaxWidth().height(14.dp).background(colors.gr))
            NameField(
                label = stringResource(R.string.collection_name_question),
                name = state.name,
                onType = onType,
                onDone = onSave,
                wrong = state.problem != null,
            )
            state.problem?.let { Problem(it) }
            if (state.problem == null) {
                Text(
                    text = stringResource(R.string.collection_new_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mute,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
        FootButton(
            stringResource(if (state.saving) R.string.saving else R.string.collection_start),
            onSave,
            enabled = state.canSave,
        )
    }
}

/**
 * The screen that renames and deletes a collection (COL-3), with the question before a delete.
 *
 * Throws no exceptions.
 *
 * @param state the collection and what came of the last try.
 * @param onType called with the new text of the field.
 * @param onSave called for "Save changes".
 * @param onBack called when the user taps the arrow.
 * @param onRetry called to ask for the collection again.
 * @param onDelete called when the user taps the bin.
 * @param onConfirm called when the user confirms the delete.
 * @param onKeep called when the user keeps the collection.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun EditCollectionScreen(
    state: EditCollectionState,
    onType: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onConfirm: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TaxiTheme.colors
    val open = state as? EditCollectionState.Open
    val focus = LocalFocusManager.current
    NameFrame(modifier) {
        ScreenHeader(
            stringResource(R.string.collection_edit_title),
            onBack,
            enabled = open?.saving != true,
            back = true,
        ) {
            if (open != null) {
                IconButton(
                    // Or the keyboard comes back when the question closes, and moves the buttons.
                    onClick = {
                        focus.clearFocus()
                        onDelete()
                    },
                    enabled = !open.saving,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_trash),
                        contentDescription = stringResource(R.string.collection_delete_action),
                        tint = colors.ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            when (state) {
                EditCollectionState.Loading ->
                    Spinner(Modifier.fillMaxWidth().padding(top = 96.dp))
                is EditCollectionState.NotLoaded -> LoadFailed(state.failure, onRetry)
                is EditCollectionState.Open -> {
                    NameField(
                        label = stringResource(R.string.collection_name),
                        name = state.name,
                        onType = onType,
                        onDone = onSave,
                        wrong = state.problem != null,
                        plain = true,
                    )
                    state.problem?.let { Problem(it) }
                }
                // Both close the screen.
                EditCollectionState.Saved, EditCollectionState.Gone -> Unit
            }
        }
        if (open != null) {
            FootButton(
                stringResource(if (open.saving) R.string.saving else R.string.save_changes),
                onSave,
                enabled = open.canSave,
            )
            open.question?.let { DeleteQuestionSlip(open, it, onConfirm, onKeep) }
        }
    }
}

/**
 * The drawing of a new collection, as in the design: a first stone and the outlines of those that
 * its expenses become. Decoration only, so TalkBack skips it.
 *
 * Throws no exceptions.
 */
@Composable
private fun StonesToCome() {
    val colors = TaxiTheme.colors
    Canvas(Modifier.size(190.dp, 175.dp)) {
        val height = 35.dp.toPx()
        val outline = Stroke(
            width = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
        )
        STONES.forEachIndexed { index, (left, width) ->
            translate(left.dp.toPx(), index * height) {
                val path = stonePath(width.dp.toPx(), height, seed = index)
                if (index == STONES.lastIndex) {
                    drawPath(path, colors.s2)
                } else {
                    drawPath(path, colors.edge, style = outline)
                }
            }
        }
    }
}

/**
 * The frame of the two screens with a name: the page, with room for the keyboard.
 *
 * Throws no exceptions.
 *
 * @param modifier changes the size or place of the screen.
 * @param content the screen, from top to bottom.
 */
@Composable
private fun NameFrame(
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        content = content,
    )
}

/**
 * The field of a name over a line, under its label: in large writing in the middle for a new
 * collection, and plain as the fields of a form to rename one. The label is part of the field, so
 * that TalkBack keeps naming it when it has text.
 *
 * Throws no exceptions.
 *
 * @param label what the field asks for.
 * @param name its text.
 * @param onType called with the new text.
 * @param onDone called for the keyboard's Done key.
 * @param wrong whether the name was refused, which the line shows with a message below it.
 * @param plain whether it is the field of a form, small and at the start.
 */
@Composable
private fun NameField(
    label: String,
    name: String,
    onType: (String) -> Unit,
    onDone: () -> Unit,
    wrong: Boolean,
    plain: Boolean = false,
) {
    val colors = TaxiTheme.colors
    val line = when {
        wrong -> colors.red
        plain -> colors.line
        else -> colors.act
    }
    val style: TextStyle = if (plain) {
        MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, color = colors.ink)
    } else {
        MaterialTheme.typography.titleLarge.copy(
            fontSize = 26.sp,
            lineHeight = 1.3.em,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
    }
    val across = if (plain) Alignment.Start else Alignment.CenterHorizontally
    BasicTextField(
        value = name,
        onValueChange = onType,
        textStyle = style,
        cursorBrush = SolidColor(colors.act),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        decorationBox = { field ->
            Column(
                horizontalAlignment = across,
                verticalArrangement = Arrangement.spacedBy(if (plain) 0.dp else 5.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mute,
                )
                Box(
                    contentAlignment = if (plain) Alignment.CenterStart else Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .drawBehind {
                            val width = 2.dp.toPx()
                            drawLine(
                                line,
                                Offset(0f, size.height - width / 2),
                                Offset(size.width, size.height - width / 2),
                                width,
                            )
                        },
                ) { field() }
            }
        },
    )
}

/**
 * Says why the name was not saved. TalkBack reads it when it appears.
 *
 * Throws no exceptions.
 *
 * @param problem why not.
 */
@Composable
private fun Problem(problem: NameProblem) {
    val text = when (problem) {
        is NameProblem.Used -> stringResource(R.string.collection_name_used, problem.name)
        NameProblem.Limit -> stringResource(R.string.collection_limit)
        is NameProblem.Refused -> problem.reason ?: stringResource(R.string.not_saved_other)
        is NameProblem.Failed -> stringResource(
            when (problem.failure) {
                ApiFailure.NoConnection -> R.string.not_saved_offline
                is ApiFailure.RateLimited -> R.string.not_saved_too_many
                else -> R.string.not_saved_other
            },
        )
    }
    ErrorMessage(text, Modifier.padding(horizontal = 6.dp))
}

/**
 * The question before a collection is deleted, like the one of an expense: yellow, never red. It
 * says that the expenses stay.
 *
 * Throws no exceptions.
 *
 * @param open the collection.
 * @param question whether the delete is running, or why the last one failed.
 * @param onConfirm called when the user confirms.
 * @param onKeep called when the user keeps the collection.
 */
@Composable
private fun DeleteQuestionSlip(
    open: EditCollectionState.Open,
    question: DeleteQuestion,
    onConfirm: () -> Unit,
    onKeep: () -> Unit,
) {
    val colors = TaxiTheme.colors
    val collection = open.original
    Slip(
        title = stringResource(R.string.collection_delete_title),
        stripe = colors.dg,
        onDismiss = onKeep,
    ) {
        SlipText(
            if (collection.expenseCount == 0) {
                stringResource(R.string.collection_delete_empty, collection.name)
            } else {
                pluralStringResource(
                    R.plurals.collection_delete_text,
                    collection.expenseCount,
                    collection.name,
                    collection.expenseCount,
                )
            },
        )
        question.failure?.let { DeleteProblem(it) }
        Button(
            onClick = onConfirm,
            enabled = !question.deleting,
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
                        question.deleting -> R.string.deleting
                        question.failure != null -> R.string.retry
                        else -> R.string.delete_confirm
                    },
                ),
            )
        }
        Button(
            onClick = onKeep,
            enabled = !question.deleting,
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
