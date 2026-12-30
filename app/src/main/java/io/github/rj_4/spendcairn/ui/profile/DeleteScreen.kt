package io.github.rj_4.spendcairn.ui.profile

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.session.Deletion
import io.github.rj_4.spendcairn.ui.session.ErrorMessage
import io.github.rj_4.spendcairn.ui.session.Pile
import io.github.rj_4.spendcairn.ui.session.PilePaint
import io.github.rj_4.spendcairn.ui.session.StonePile
import io.github.rj_4.spendcairn.ui.session.height
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** The heading grows with the text size only up to this, or "everything?" breaks in two. */
private const val LARGEST_TITLE_SCALE = 1.15f

/**
 * Asks whether to delete the account (PROF-3), as `delacc.png` in the design: a whole screen in the
 * danger colour, the same in light and dark mode. All below the arrow scrolls.
 *
 * Throws no exceptions.
 *
 * @param typed what the field holds.
 * @param confirmed whether that allows the deletion.
 * @param email the masked email address of the account, or `null` while it is not known.
 * @param expenseCount how many expenses the user has, or `null` while it is not known.
 * @param deletion how far the deletion is.
 * @param onType called when the user types.
 * @param onDelete called when the user taps "Delete account" or "Retry".
 * @param onClose called when the user taps the arrow back. It cannot while the account is deleted.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun DeleteScreen(
    typed: String,
    confirmed: Boolean,
    email: String?,
    expenseCount: Int?,
    deletion: Deletion,
    onType: (String) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TaxiTheme.colors
    DarkSystemBarIcons()
    val sending = deletion == Deletion.SENDING
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.dg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        IconButton(onClick = onClose, enabled = !sending, modifier = Modifier.padding(start = 6.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_back),
                contentDescription = stringResource(R.string.back),
                tint = colors.ondg.copy(alpha = if (sending) 0.38f else 1f),
                modifier = Modifier.size(22.dp),
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // At least as high as the space, so that the picture can stand in the middle of it.
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(bottom = 6.dp),
            ) {
                Title()
                StonePile(
                    Pile.Delete,
                    ground = true,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .fillMaxWidth()
                        .height(Pile.Delete.height(ground = true)),
                    paint = PilePaint(
                        stones = listOf(colors.ondg, lerp(colors.dg, colors.ondg, 0.72f)),
                        gap = colors.dg,
                        ground = colors.ondg.copy(alpha = 0.25f),
                    ),
                )
                Confirmation(typed, confirmed, email, expenseCount, deletion, onType, onDelete)
            }
        }
    }
}

/** The heading of the screen. Throws no exceptions. */
@Composable
private fun Title() {
    val scale = LocalDensity.current.fontScale
    val size = 46.sp * (minOf(scale, LARGEST_TITLE_SCALE) / scale)
    Text(
        text = stringResource(R.string.wipe_title),
        style = MaterialTheme.typography.titleLarge.copy(fontSize = size, lineHeight = 1.15.em),
        color = TaxiTheme.colors.ondg,
        modifier = Modifier.padding(horizontal = 18.dp).semantics { heading() },
    )
}

/**
 * Whose account goes and what is lost, the field for the word, what became of the last try and the button. The last two
 * are scrolled into view when there is something to say.
 *
 * Throws no exceptions.
 *
 * @param typed what the field holds.
 * @param confirmed whether that allows the deletion.
 * @param email the masked email address of the account, or `null` while it is not known.
 * @param expenseCount how many expenses the user has, or `null` while it is not known.
 * @param deletion how far the deletion is.
 * @param onType called when the user types.
 * @param onDelete called when the user taps the button.
 */
@Composable
private fun Confirmation(
    typed: String,
    confirmed: Boolean,
    email: String?,
    expenseCount: Int?,
    deletion: Deletion,
    onType: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = TaxiTheme.colors
    val body = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp)
    val focus = LocalFocusManager.current
    val sending = deletion == Deletion.SENDING
    val problem = when (deletion) {
        Deletion.NO_ANSWER -> R.string.wipe_no_answer
        Deletion.FAILED -> R.string.wipe_failed
        Deletion.NOT_DELETED -> R.string.wipe_not_deleted
        Deletion.TOO_MANY_TRIES -> R.string.wipe_too_many
        Deletion.IDLE, Deletion.SENDING -> null
    }
    val result = remember { BringIntoViewRequester() }
    LaunchedEffect(problem) { if (problem != null) result.bringIntoView() }
    Column(Modifier.padding(horizontal = 18.dp)) {
        if (email != null) {
            Text(
                text = email,
                style = body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ondg,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Text(
            text = when (expenseCount) {
                null -> stringResource(R.string.wipe_text_unknown)
                0 -> stringResource(R.string.wipe_text_none)
                else -> pluralStringResource(R.plurals.wipe_text_count, expenseCount, expenseCount)
            },
            style = body,
            color = colors.ondg,
        )
        BasicTextField(
            value = typed,
            onValueChange = onType,
            readOnly = sending,
            singleLine = true,
            textStyle = body.copy(color = colors.ondg, letterSpacing = 0.08.em),
            // Capital letters from the start, and no suggestions that add a space.
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            cursorBrush = SolidColor(colors.ondg),
            decorationBox = { field ->
                // The label is inside, so that TalkBack reads it with the field.
                Column {
                    Text(
                        text = stringResource(R.string.wipe_type),
                        style = body.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ondg,
                        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                    )
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, colors.ondg, Corners)
                            .heightIn(min = 50.dp)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        field()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Column(Modifier.bringIntoViewRequester(result)) {
            if (problem != null) {
                // In light colours also in dark mode, as the whole screen looks the same in both.
                TaxiTheme(dark = false) {
                    ErrorMessage(stringResource(problem), Modifier.padding(top = 10.dp))
                }
            }
            Button(
                onClick = {
                    // The keyboard goes, so that the answer can be seen.
                    focus.clearFocus()
                    onDelete()
                },
                enabled = confirmed && !sending,
                shape = Corners,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.ondg,
                    contentColor = colors.dg,
                    disabledContainerColor = colors.ondg.copy(alpha = 0.2f),
                    disabledContentColor = colors.ondg.copy(alpha = 0.7f),
                ),
                modifier = Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 50.dp),
            ) {
                Text(
                    text = stringResource(
                        when {
                            sending -> R.string.wipe_deleting
                            deletion == Deletion.NO_ANSWER || deletion == Deletion.FAILED ||
                                deletion == Deletion.NOT_DELETED -> R.string.retry
                            else -> R.string.wipe_account
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics {
                        if (sending) liveRegion = LiveRegionMode.Polite
                    },
                )
            }
        }
    }
}

/**
 * Keeps the signs of the status and navigation bars dark while this screen is shown: it is yellow
 * also in dark mode. Afterwards they follow the phone's mode again, as everywhere else.
 *
 * Throws no exceptions.
 */
@Composable
private fun DarkSystemBarIcons() {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val scrim = TaxiTheme.colors.dg.toArgb()
    DisposableEffect(activity) {
        val style = SystemBarStyle.light(scrim, scrim)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose { activity.enableEdgeToEdge() }
    }
}
