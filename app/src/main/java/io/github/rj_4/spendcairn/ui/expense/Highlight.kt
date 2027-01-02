package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

/** What separates the words of a search. */
private val SPACES = Regex("\\s+")

/**
 * A text with the words of a search marked, as in the results of a search (LIST-6, COL-9). Each
 * word is marked wherever it stands, ignoring capitals. The characters stay the same, so TalkBack
 * reads what it did.
 *
 * Throws no exceptions.
 *
 * @param text the text to show.
 * @param search what was searched for. Empty marks nothing.
 * @param mark the colour behind a match.
 * @return the text.
 */
internal fun highlighted(text: String, search: String, mark: Color): AnnotatedString =
    buildAnnotatedString {
        append(text)
        search.split(SPACES).filter { it.isNotEmpty() }.forEach { word ->
            var start = text.indexOf(word, ignoreCase = true)
            while (start >= 0) {
                addStyle(SpanStyle(background = mark), start, start + word.length)
                start = text.indexOf(word, start + word.length, ignoreCase = true)
            }
        }
    }
