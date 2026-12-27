package io.github.rj_4.spendcairn.ui.session

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/** Below this height the buttons of the notice scroll with its text. */
private val SHORT_SCREEN = 480.dp

/**
 * The privacy notice: the server's title and paragraphs. It is read from the login screen, with a
 * button back, or accepted, with a button that accepts and one that does not and logs out. It is
 * not drawn in the design, so it follows the other message screens.
 *
 * The text scrolls, and the buttons stay at the bottom. On a short screen, such as a phone on its
 * side, fixed buttons could leave no room for the text, so they scroll with it instead. A problem
 * is then said above the title, and the screen goes to the top when one arrives, so that it is seen.
 * A new version of the notice starts at the top.
 *
 * Throws no exceptions.
 *
 * @param notice what the server says.
 * @param button text of the main button. A button that accepts must say that it also confirms the
 *   age.
 * @param onClick called when the user taps the main button.
 * @param modifier changes the size or place of the screen.
 * @param enabled whether the buttons can be tapped.
 * @param problem why the last tap did not work, or `null`.
 * @param onDecline called when the user does not accept, or `null` when the notice is only read.
 */
@Composable
internal fun NoticeScreen(
    notice: Notice,
    button: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    problem: String? = null,
    onDecline: (() -> Unit)? = null,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val short = maxHeight < SHORT_SCREEN
        // Starts at the top again when the version changes. Not with key() around
        // rememberScrollState(): that crashed Compose when a longer text arrived.
        val scroll = rememberSaveable(notice.version, saver = ScrollState.Saver) { ScrollState(0) }
        // On a short screen the foot is below the text, where a problem would not be seen.
        LaunchedEffect(problem) {
            if (short && problem != null) scroll.scrollTo(0)
        }
        val message: @Composable () -> Unit = {
            if (problem != null) {
                ErrorMessage(problem, Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp))
            }
        }
        val foot: @Composable () -> Unit = {
            // Shows where the text ends.
            HorizontalDivider(color = TaxiTheme.colors.line)
            if (!short) message()
            FootButton(button, onClick, enabled)
            if (onDecline != null) {
                FootButton(stringResource(R.string.notice_decline), onDecline, enabled, outlined = true)
            }
        }
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
                if (short) message()
                Column(Modifier.padding(horizontal = 18.dp, vertical = 24.dp)) {
                    Text(
                        text = notice.title,
                        style = MaterialTheme.typography.headlineMedium
                            .copy(lineBreak = LineBreak.Heading),
                        color = TaxiTheme.colors.ink,
                        modifier = Modifier.semantics {
                            heading()
                            liveRegion = LiveRegionMode.Polite
                        },
                    )
                    notice.paragraphs.forEach {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyLarge
                                .copy(lineBreak = LineBreak.Paragraph),
                            color = TaxiTheme.colors.ink,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                if (short) foot()
            }
            if (!short) foot()
        }
    }
}
