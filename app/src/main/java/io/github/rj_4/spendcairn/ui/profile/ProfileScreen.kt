package io.github.rj_4.spendcairn.ui.profile

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.session.Pile
import io.github.rj_4.spendcairn.ui.session.StonePile
import io.github.rj_4.spendcairn.ui.session.height
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * Who the user is and what belongs to the account, as `profile.png` in the design. It has no row
 * for the admin screens. All of it scrolls.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name.
 * @param state the email address, as far as it is known.
 * @param version version name of the app.
 * @param scroll where the screen is scrolled to.
 * @param onEditName called when the user taps "Display name".
 * @param onNotice called when the user taps "Privacy notice".
 * @param onRetry called when the user asks again for what could not be loaded.
 * @param onLogOut called when the user taps "Log out".
 * @param onDelete called when the user taps "Delete account".
 * @param onClose called when the user taps the arrow back.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun ProfileScreen(
    displayName: String,
    state: ProfileState,
    version: String,
    scroll: ScrollState,
    onEditName: () -> Unit,
    onNotice: () -> Unit,
    onRetry: () -> Unit,
    onLogOut: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(title = stringResource(R.string.profile), onClose = onClose, back = true)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
            Who(displayName, state, onRetry)
            HorizontalDivider(color = TaxiTheme.colors.line)
            ProfileRow(
                icon = R.drawable.ic_user,
                label = stringResource(R.string.profile_display_name),
                value = displayName,
                end = R.drawable.ic_edit,
                action = stringResource(R.string.profile_change_name),
                onClick = onEditName,
            )
            ProfileRow(
                icon = R.drawable.ic_shield,
                label = stringResource(R.string.profile_privacy_notice),
                end = R.drawable.ic_next,
                onClick = onNotice,
            )
            ProfileRow(
                icon = R.drawable.ic_info,
                label = stringResource(R.string.profile_app_version),
                value = version,
            )
            Spacer(Modifier.height(14.dp))
            FootButton(
                text = stringResource(R.string.log_out),
                onClick = onLogOut,
                outlined = true,
                icon = R.drawable.ic_logout,
            )
            TextButton(
                onClick = onDelete,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 12.dp)
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.wipe_account),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline,
                    ),
                    color = TaxiTheme.colors.red,
                )
            }
        }
    }
}

/**
 * The stones with the user's name and masked email address. With large text they stand above them.
 * Under them it says when the address could not be loaded, with "Retry".
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name.
 * @param state the email address, as far as it is known.
 * @param onRetry called when the user taps "Retry".
 */
@Composable
private fun Who(displayName: String, state: ProfileState, onRetry: () -> Unit) {
    val colors = TaxiTheme.colors
    val stones: @Composable () -> Unit = {
        StonePile(
            Pile.Profile,
            ground = false,
            modifier = Modifier.size(Pile.Profile.width.dp, Pile.Profile.height(ground = false)),
        )
    }
    val words: @Composable () -> Unit = {
        Column {
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleLarge
                    .copy(fontSize = 21.sp, lineHeight = 1.25.em),
                color = colors.ink,
            )
            val small = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp)
            state.email?.let { Text(it, style = small, color = colors.mute) }
            if (state.loading && state.email == null) {
                Text(
                    text = stringResource(R.string.loading),
                    style = small,
                    color = colors.mute,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
    val frame = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 12.dp)
    if (LocalDensity.current.fontScale >= LARGE_TEXT) {
        Column(frame, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            stones()
            words()
        }
    } else {
        Row(
            modifier = frame,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            stones()
            words()
        }
    }
    // Not said while an address is shown: only asking again after a save failed then.
    state.loadFailure?.takeIf { state.email == null }?.let { failure ->
        Column(Modifier.padding(horizontal = 18.dp)) {
            Text(
                text = stringResource(
                    if (failure == ApiFailure.NoConnection) {
                        R.string.profile_email_failed_offline
                    } else {
                        R.string.profile_email_failed
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mute,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    text = stringResource(R.string.retry),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline,
                    ),
                    color = colors.ink,
                )
            }
        }
    }
}

/**
 * One row of Profile with its line below, `.rw` in the design. A value that does not fit beside
 * its label goes below it. TalkBack reads the row as one thing.
 *
 * Throws no exceptions.
 *
 * @param icon sign at the start.
 * @param label what the row is.
 * @param value what it says, or `null`.
 * @param end sign at the end, or `null`.
 * @param action what a tap does, for TalkBack, or `null` for its usual words.
 * @param onClick called when the user taps the row, or `null` for a row that only shows.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileRow(
    @DrawableRes icon: Int,
    label: String,
    value: String? = null,
    @DrawableRes end: Int? = null,
    action: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = TaxiTheme.colors
    val style = MaterialTheme.typography.bodyLarge
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClickLabel = action, role = Role.Button, onClick = onClick)
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                },
            )
            .heightIn(min = 54.dp)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(22.dp),
        )
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = style, color = colors.ink, modifier = Modifier.padding(end = 12.dp))
            if (value != null) Text(value, style = style, color = colors.mute)
        }
        if (end != null) {
            Icon(
                painter = painterResource(end),
                contentDescription = null,
                tint = if (value != null) colors.mute else colors.ink,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    HorizontalDivider(color = colors.line)
}
