package io.github.rj_4.spendcairn.ui.session

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.ui.theme.GoogleButtonEdge
import io.github.rj_4.spendcairn.ui.theme.GoogleButtonFill
import io.github.rj_4.spendcairn.ui.theme.GoogleButtonText
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The login screen, as `login.png` in the design. Its last line says what tapping the button
 * confirms and accepts.
 *
 * Everything scrolls, and the pile of stones only gets the room that the words leave, so that
 * nothing is cut off with large text.
 *
 * Throws no exceptions.
 *
 * @param state what to show.
 * @param onContinueWithGoogle called when the user taps "Continue with Google".
 * @param onOpenNotice called when the user taps the link to the privacy notice.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun LoginScreen(
    state: SessionState.LoggedOut,
    onContinueWithGoogle: () -> Unit,
    onOpenNotice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TaxiTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            // Not at the bottom: the panel reaches behind the navigation bar, as in the design.
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
    ) {
        val screenHeight = maxHeight
        Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = screenHeight)) {
            StonePile(Pile.Login, ground = false, Modifier.weight(1f).fillMaxWidth())
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.gr)
                    .navigationBarsPadding()
                    // Compose keeps a line of Laila as high as the font, taller than the design's
                    // line. So there is less space above and below the heading than in app.css.
                    .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
            ) {
                Text(
                    text = stringResource(R.string.login_title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 40.sp,
                        lineHeight = 1.15.em,
                    ),
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.login_tagline),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 18.sp,
                        lineBreak = LineBreak.Paragraph,
                    ),
                    color = colors.ink,
                    modifier = Modifier.padding(bottom = 24.dp),
                )
                state.farewell?.let {
                    Text(
                        text = stringResource(it.text),
                        style = MaterialTheme.typography.bodyLarge
                            .copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                state.problem?.let {
                    ErrorMessage(stringResource(it.text), Modifier.padding(bottom = 12.dp))
                }
                GoogleButton(state.signingIn, onContinueWithGoogle)
                Text(
                    text = consent(state.notice != null, onOpenNotice),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 1.4.em,
                        lineBreak = LineBreak.Paragraph,
                    ),
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        }
    }
}

/**
 * The button that Google's branding rules describe. While a login runs it says so and waits.
 *
 * Throws no exceptions.
 *
 * @param signingIn whether a login is running.
 * @param onClick called when the user taps it.
 */
@Composable
private fun GoogleButton(signingIn: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !signingIn,
        shape = Corners,
        border = BorderStroke(1.dp, GoogleButtonEdge),
        colors = ButtonDefaults.buttonColors(
            containerColor = GoogleButtonFill,
            contentColor = GoogleButtonText,
            disabledContainerColor = GoogleButtonFill,
            disabledContentColor = GoogleButtonText,
        ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
    ) {
        if (signingIn) {
            CircularProgressIndicator(Modifier.size(20.dp), GoogleButtonText, strokeWidth = 2.dp)
        } else {
            Image(painterResource(R.drawable.ic_google), null, Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(if (signingIn) R.string.login_signing_in else R.string.login_google),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The line under the button. It links to the privacy notice when the app has loaded it. Without
 * the notice there is nothing to link to, so the line says that accepting it comes after the login.
 *
 * Throws no exceptions.
 *
 * @param hasNotice whether the notice was loaded.
 * @param onOpenNotice called when the user taps the link.
 * @return the line.
 */
@Composable
private fun consent(hasNotice: Boolean, onOpenNotice: () -> Unit): AnnotatedString {
    if (!hasNotice) return AnnotatedString(stringResource(R.string.login_consent_without_notice))
    val link = stringResource(R.string.login_notice_link)
    val line = stringResource(R.string.login_consent, link)
    val start = line.indexOf(link)
    return buildAnnotatedString {
        append(line)
        addLink(
            LinkAnnotation.Clickable(
                tag = "notice",
                styles = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline)),
            ) { onOpenNotice() },
            start,
            start + link.length,
        )
    }
}

/** The words about an account that was just deleted. */
private val Farewell.text: Int
    get() = when (this) {
        Farewell.DELETED -> R.string.login_account_deleted
        Farewell.CHECK_DELETED -> R.string.login_check_deleted
    }

/** The words for a login that did not work. */
private val LoginProblem.text: Int
    get() = when (this) {
        LoginProblem.Google -> R.string.login_problem_google
        is LoginProblem.Server ->
            if (failure is ApiFailure.RateLimited) {
                R.string.problem_too_many_tries
            } else {
                R.string.login_problem_server
            }
    }
