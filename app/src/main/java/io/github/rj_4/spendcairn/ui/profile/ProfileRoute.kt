package io.github.rj_4.spendcairn.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.data.ProfileRepository

/**
 * Profile with the screens that change the display name and show the privacy notice, connected to
 * their ViewModel. The back button leaves those two for Profile.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name.
 * @param profiles the user's profile.
 * @param drafts saved state that keeps the typed name, and that logout empties.
 * @param installedVersion version name of the app.
 * @param onLogOut called when the user taps "Log out".
 * @param onClose called when the user taps the arrow back.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun ProfileRoute(
    displayName: String,
    profiles: ProfileRepository,
    drafts: SavedStateHandle,
    installedVersion: String,
    onLogOut: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = viewModel { ProfileViewModel(profiles, drafts) }
    val state = viewModel.state
    // Kept while the name or the notice is shown over Profile.
    val scroll = rememberScrollState()
    val edit = state.edit
    val notice = state.notice
    when {
        edit != null -> {
            // Back is taken also while the name is sent, so that nothing else closes it then.
            BackHandler(onBack = viewModel::closeName)
            NameScreen(
                edit = edit,
                onType = viewModel::type,
                onSave = viewModel::saveName,
                onClose = viewModel::closeName,
                modifier = modifier,
            )
        }
        notice != null -> {
            BackHandler(onBack = viewModel::closeNotice)
            ProfileNoticeScreen(
                view = notice,
                onRetry = viewModel::openNotice,
                onClose = viewModel::closeNotice,
                modifier = modifier,
            )
        }
        else -> ProfileScreen(
            displayName = displayName,
            state = state,
            version = installedVersion,
            scroll = scroll,
            onEditName = { viewModel.editName(displayName) },
            onNotice = viewModel::openNotice,
            onRetry = viewModel::load,
            onLogOut = onLogOut,
            onClose = onClose,
            modifier = modifier,
        )
    }
}
