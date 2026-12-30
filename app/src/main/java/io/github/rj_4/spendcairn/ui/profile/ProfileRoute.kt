package io.github.rj_4.spendcairn.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.data.ProfileRepository
import io.github.rj_4.spendcairn.ui.session.Deletion
import kotlinx.coroutines.flow.StateFlow

/**
 * What Profile needs to delete the account (PROF-3). The session does it, because it ends then.
 *
 * @property state how far the deletion is.
 * @property delete sends it.
 * @property dismiss forgets why the last one did not work.
 */
class AccountDeletion(
    val state: StateFlow<Deletion>,
    val delete: () -> Unit,
    val dismiss: () -> Unit,
)

/**
 * Profile with the screens that change the display name, show the privacy notice and delete the
 * account, connected to their ViewModel. The back button leaves those for Profile, but not while
 * the account is being deleted.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name.
 * @param profiles the user's profile.
 * @param drafts saved state that keeps what is typed, and that logout empties.
 * @param deletion deletes the account.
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
    deletion: AccountDeletion,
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
    val delete = state.delete
    when {
        delete != null -> {
            val deleting by deletion.state.collectAsStateWithLifecycle()
            val close = {
                if (deletion.state.value != Deletion.SENDING) {
                    deletion.dismiss()
                    viewModel.closeDelete()
                }
            }
            BackHandler(onBack = close)
            DeleteScreen(
                typed = delete,
                confirmed = state.deleteConfirmed,
                email = state.email,
                expenseCount = state.expenseCount,
                deletion = deleting,
                onType = viewModel::typeDelete,
                onDelete = deletion.delete,
                onClose = close,
                modifier = modifier,
            )
        }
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
            onDelete = viewModel::openDelete,
            onClose = onClose,
            modifier = modifier,
        )
    }
}
