package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The icon that opens the search of a list (LIST-6, COL-9), beside the avatar.
 *
 * Throws no exceptions.
 *
 * @param name what TalkBack calls it, such as "Search expenses".
 * @param onClick called when the user taps it.
 */
@Composable
internal fun SearchButton(name: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = name,
            tint = TaxiTheme.colors.ink,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * The open search box, in place of the top of a list, with a cross that closes it. The keyboard's
 * Search key searches at once and closes the keyboard.
 *
 * Throws no exceptions.
 *
 * @param text what is typed.
 * @param hint what is shown while nothing is typed. It is also what TalkBack calls the box.
 * @param takeFocus whether the box takes the cursor, and so opens the keyboard, when it appears.
 * @param onType called with the new text.
 * @param onSearch called for the Search key.
 * @param onClose called when the user taps the cross.
 */
@Composable
internal fun SearchBox(
    text: String,
    hint: String,
    takeFocus: Boolean,
    onType: (String) -> Unit,
    onSearch: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = TaxiTheme.colors
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, color = colors.ink)
    LaunchedEffect(Unit) { if (takeFocus) requester.requestFocus() }
    BasicTextField(
        value = text,
        onValueChange = onType,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(colors.act),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                onSearch()
                focus.clearFocus()
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { field ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) colors.act else colors.edge,
                        shape = Corners,
                    )
                    .heightIn(min = 48.dp)
                    .padding(start = 13.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    // With text the hint is gone, and TalkBack would read the box without a name.
                    // So the sign carries it then.
                    contentDescription = if (text.isEmpty()) null else hint,
                    tint = colors.mute,
                    modifier = Modifier.size(20.dp),
                )
                Box(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    if (text.isEmpty()) Text(hint, style = style, color = colors.mute)
                    field()
                }
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.search_close),
                        tint = colors.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
    )
}
