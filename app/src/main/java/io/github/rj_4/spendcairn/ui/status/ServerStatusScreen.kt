package io.github.rj_4.spendcairn.ui.status

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * Connects the screen to its ViewModel. It checks the server while the app is in front: at once on
 * return, and then again and again.
 *
 * Throws no exceptions.
 *
 * @param viewModel holds the state of the screen.
 */
@Composable
fun ServerStatusRoute(viewModel: ServerStatusViewModel) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.keepChecking() }
    }
    ServerStatusScreen(status = status, onCheckAgain = viewModel::checkAgain)
}

/**
 * The temporary screen of step 0.3. It says in words whether the server can be reached.
 *
 * The picture and text scroll, and the button stays at the bottom, so that everything can be reached
 * with the largest text.
 *
 * Throws no exceptions.
 *
 * @param status what to show.
 * @param onCheckAgain called when the user taps "Check again".
 * @param modifier changes the size or place of the screen.
 */
@Composable
fun ServerStatusScreen(
    status: ServerStatus,
    onCheckAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // As in the design on a normal screen, and smaller when there is little room.
            val pictureHeight = (maxHeight * 0.5f).coerceIn(CairnHeight, 340.dp)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                CairnPicture(Modifier.fillMaxWidth().height(pictureHeight))
                Text(
                    text = stringResource(status.title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TaxiTheme.colors.ink,
                    modifier = Modifier
                        .padding(start = 18.dp, end = 18.dp, top = 24.dp)
                        .semantics {
                            heading()
                            // TalkBack reads the new answer when it changes.
                            liveRegion = LiveRegionMode.Polite
                        },
                )
                Text(
                    text = stringResource(status.text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TaxiTheme.colors.mute,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
                )
            }
        }
        Button(
            onClick = onCheckAgain,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 6.dp)
                .fillMaxWidth()
                .heightIn(min = 50.dp),
        ) {
            Text(
                text = stringResource(R.string.server_check_again),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The heading that belongs to a status. */
@get:StringRes
private val ServerStatus.title: Int
    get() = when (this) {
        ServerStatus.Checking -> R.string.server_checking_title
        ServerStatus.Reachable -> R.string.server_reachable_title
        ServerStatus.Unreachable -> R.string.server_unreachable_title
    }

/** The sentence under the heading that belongs to a status. */
@get:StringRes
private val ServerStatus.text: Int
    get() = when (this) {
        ServerStatus.Checking -> R.string.server_checking_text
        ServerStatus.Reachable -> R.string.server_reachable_text
        ServerStatus.Unreachable -> R.string.server_unreachable_text
    }
