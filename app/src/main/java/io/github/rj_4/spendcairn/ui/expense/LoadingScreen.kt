package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

// What the screens of expenses show while expenses are not there.

/**
 * The sign that the app is waiting.
 *
 * Throws no exceptions.
 *
 * @param modifier changes the size or place of the box around it.
 */
@Composable
internal fun Spinner(modifier: Modifier) {
    val loading = stringResource(R.string.loading)
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            color = TaxiTheme.colors.act,
            modifier = Modifier.semantics {
                contentDescription = loading
                liveRegion = LiveRegionMode.Polite
            },
        )
    }
}

/**
 * Says why expenses could not be loaded, and offers Retry (APP-3).
 *
 * Throws no exceptions.
 *
 * @param failure why it could not.
 * @param onRetry called when the user taps "Retry".
 */
@Composable
internal fun LoadFailed(failure: ApiFailure, onRetry: () -> Unit) {
    val (title, text) = when (failure) {
        ApiFailure.NoConnection -> R.string.no_connection_title to R.string.no_connection_text
        is ApiFailure.RateLimited -> R.string.rate_limited_title to R.string.rate_limited_text
        else -> R.string.unavailable_title to R.string.unavailable_text
    }
    Message(
        title = stringResource(title),
        text = stringResource(text),
        button = stringResource(R.string.retry),
        onClick = onRetry,
    )
}

/**
 * A short message in place of expenses. TalkBack reads its heading when it appears.
 *
 * Throws no exceptions.
 *
 * @param title the heading.
 * @param text the words under it.
 * @param button text of the button, or `null` for none.
 * @param onClick called when the user taps the button.
 * @param link text of an underlined choice under the button, or `null` for none.
 * @param onLink called when the user taps the link.
 * @param top room above the title, less under a drawing.
 */
@Composable
internal fun Message(
    title: String,
    text: String,
    button: String?,
    onClick: () -> Unit,
    link: String? = null,
    onLink: () -> Unit = {},
    top: Dp = 64.dp,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(top = top, bottom = 16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, lineHeight = 1.25.em),
            color = TaxiTheme.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 18.dp)
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = TaxiTheme.colors.mute,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp),
        )
        if (button != null) FootButton(button, onClick)
        if (link != null) {
            TextButton(onClick = onLink) {
                Text(
                    text = link,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline,
                    ),
                    color = TaxiTheme.colors.ink,
                )
            }
        }
    }
}
