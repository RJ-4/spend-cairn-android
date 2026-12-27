package io.github.rj_4.spendcairn.ui.session

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.GoogleSignIn
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * Connects the screens of the session to their ViewModel.
 *
 * Throws no exceptions.
 *
 * @param viewModel holds where the user is.
 * @param google Google sign-in for the activity that shows the screens.
 * @param installedVersion version name of the app.
 */
@Composable
fun SessionRoute(viewModel: SessionViewModel, google: GoogleSignIn, installedVersion: String) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SessionScreen(
        state = state,
        installedVersion = installedVersion,
        onContinueWithGoogle = { viewModel.continueWithGoogle(google) },
        onAcceptNotice = viewModel::acceptNotice,
        onRetry = viewModel::retry,
        onLogOut = viewModel::logOut,
        onUseAnotherAccount = viewModel::useAnotherAccount,
    )
}

/**
 * The screen that belongs to a state of the session.
 *
 * Throws no exceptions.
 *
 * @param state where the user is.
 * @param installedVersion version name of the app, shown when it is too old.
 * @param onContinueWithGoogle called when the user taps "Continue with Google".
 * @param onAcceptNotice called when the user accepts the notice and confirms the age.
 * @param onRetry called when the user taps "Retry".
 * @param onLogOut called when the user taps "Log out", or does not accept the notice.
 * @param onUseAnotherAccount called when the user taps "Use another account".
 * @param modifier changes the size or place of the screen.
 */
@Composable
fun SessionScreen(
    state: SessionState,
    installedVersion: String,
    onContinueWithGoogle: () -> Unit,
    onAcceptNotice: () -> Unit,
    onRetry: () -> Unit,
    onLogOut: () -> Unit,
    onUseAnotherAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        SessionState.Loading -> LoadingScreen(modifier)
        is SessionState.LoggedOut ->
            LoggedOutScreens(state, onContinueWithGoogle, modifier)
        SessionState.NotOpen -> MessageScreen(
            pile = Pile.NotOpen,
            title = stringResource(R.string.not_open_title),
            paragraphs = listOf(stringResource(R.string.not_open_text)),
            modifier = modifier,
            button = stringResource(R.string.not_open_button),
            onClick = onUseAnotherAccount,
        )
        is SessionState.NoticeRequired -> NoticeScreen(
            notice = state.notice,
            button = stringResource(
                if (state.accepting) R.string.notice_accepting else R.string.notice_accept,
            ),
            onClick = onAcceptNotice,
            modifier = modifier,
            enabled = !state.accepting,
            problem = state.problem?.let {
                stringResource(
                    when (it) {
                        ApiFailure.NoticeOutdated -> R.string.notice_changed
                        is ApiFailure.RateLimited -> R.string.problem_too_many_tries
                        else -> R.string.notice_problem
                    },
                )
            },
            onDecline = onLogOut,
        )
        is SessionState.LoggedIn -> MessageScreen(
            pile = Pile.LoggedIn,
            title = stringResource(R.string.logged_in_title, state.displayName),
            paragraphs = listOf(stringResource(R.string.logged_in_text)),
            modifier = modifier,
            button = stringResource(R.string.log_out),
            onClick = onLogOut,
        )
        is SessionState.UpdateRequired -> MessageScreen(
            pile = Pile.Update,
            title = stringResource(R.string.update_title),
            paragraphs = listOf(
                stringResource(R.string.update_text),
                state.minimumVersion?.let {
                    stringResource(R.string.update_versions, installedVersion, it)
                } ?: stringResource(R.string.update_installed, installedVersion),
            ),
            modifier = modifier,
        )
        SessionState.NoConnection -> MessageScreen(
            pile = Pile.NoConnection,
            title = stringResource(R.string.no_connection_title),
            paragraphs = listOf(stringResource(R.string.no_connection_text)),
            modifier = modifier,
            button = stringResource(R.string.retry),
            onClick = onRetry,
        )
        is SessionState.Unavailable -> UnavailableScreen(state.failure, onRetry, modifier)
    }
}

/**
 * The login screen, or the notice that it links to. The back button returns from the notice.
 *
 * Throws no exceptions.
 *
 * @param state the login screen.
 * @param onContinueWithGoogle called when the user taps "Continue with Google".
 * @param modifier changes the size or place of the screen.
 */
@Composable
private fun LoggedOutScreens(
    state: SessionState.LoggedOut,
    onContinueWithGoogle: () -> Unit,
    modifier: Modifier,
) {
    // Survives a turned phone. It is forgotten when the login screen is left.
    var reading by rememberSaveable { mutableStateOf(false) }
    if (reading && state.notice != null) {
        BackHandler { reading = false }
        NoticeScreen(
            notice = state.notice,
            button = stringResource(R.string.notice_back),
            onClick = { reading = false },
            modifier = modifier,
        )
    } else {
        LoginScreen(state, onContinueWithGoogle, { reading = true }, modifier)
    }
}

/**
 * Shown while the app waits for an answer.
 *
 * Throws no exceptions.
 *
 * @param modifier changes the size or place of the screen.
 */
@Composable
private fun LoadingScreen(modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        modifier = modifier.fillMaxSize().background(TaxiTheme.colors.bg),
    ) {
        CircularProgressIndicator(color = TaxiTheme.colors.act)
        Text(
            text = stringResource(R.string.loading),
            style = MaterialTheme.typography.bodyLarge,
            color = TaxiTheme.colors.mute,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/**
 * The screen for a server that answered, but not with what the app needs. After too many requests
 * it says how long to wait.
 *
 * Throws no exceptions.
 *
 * @param failure what the server answered.
 * @param onRetry called when the user taps "Retry".
 * @param modifier changes the size or place of the screen.
 */
@Composable
private fun UnavailableScreen(failure: ApiFailure, onRetry: () -> Unit, modifier: Modifier) {
    val limited = failure as? ApiFailure.RateLimited
    val seconds = limited?.retryAfterSeconds
    MessageScreen(
        pile = Pile.Unavailable,
        title = stringResource(
            if (limited != null) R.string.rate_limited_title else R.string.unavailable_title,
        ),
        paragraphs = listOf(
            when {
                seconds != null -> pluralStringResource(R.plurals.rate_limited_seconds, seconds, seconds)
                limited != null -> stringResource(R.string.rate_limited_text)
                else -> stringResource(R.string.unavailable_text)
            },
        ),
        modifier = modifier,
        button = stringResource(R.string.retry),
        onClick = onRetry,
    )
}
