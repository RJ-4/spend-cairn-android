package io.github.rj_4.spendcairn.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.ui.expense.Message
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.session.NoticeScreen
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The privacy notice, opened from Profile (PROF-2): the screen that the login links to, with a
 * button back. While it is loading, and when it could not be loaded, a screen with the arrow back
 * says so.
 *
 * Throws no exceptions.
 *
 * @param view the notice, as far as it has arrived.
 * @param onRetry called when the user taps "Retry".
 * @param onClose called when the user goes back.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun ProfileNoticeScreen(
    view: NoticeView,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (view is NoticeView.Shown) {
        NoticeScreen(
            notice = view.notice,
            button = stringResource(R.string.notice_back),
            onClick = onClose,
            modifier = modifier,
        )
        return
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(
            title = stringResource(R.string.profile_privacy_notice),
            onClose = onClose,
            back = true,
        )
        if (view is NoticeView.Failed) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                val offline = view.failure == ApiFailure.NoConnection
                Message(
                    title = stringResource(
                        if (offline) R.string.no_connection_title else R.string.unavailable_title,
                    ),
                    text = stringResource(R.string.profile_notice_failed),
                    button = stringResource(R.string.retry),
                    onClick = onRetry,
                )
            }
        } else {
            Spinner(Modifier.weight(1f).fillMaxWidth())
        }
    }
}
