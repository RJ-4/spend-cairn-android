package io.github.rj_4.spendcairn.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The privacy notice: the server's title and paragraphs, and one button. This is a placeholder
 * until the notice screen is designed (issue 98 of spend-cairn).
 *
 * The text scrolls, and the button stays at the bottom.
 *
 * Throws no exceptions.
 *
 * @param notice what the server says.
 * @param button text of the button. A button that accepts must say that it also confirms the age.
 * @param onClick called when the user taps the button.
 * @param modifier changes the size or place of the screen.
 * @param enabled whether the button can be tapped.
 * @param problem why the last tap did not work, or `null`.
 */
@Composable
internal fun NoticeScreen(
    notice: Notice,
    button: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    problem: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 24.dp),
        ) {
            Text(
                text = notice.title,
                style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading),
                color = TaxiTheme.colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            notice.paragraphs.forEach {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Paragraph),
                    color = TaxiTheme.colors.ink,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
        if (problem != null) ErrorMessage(problem, Modifier.padding(horizontal = 6.dp))
        FootButton(button, onClick, enabled)
    }
}
