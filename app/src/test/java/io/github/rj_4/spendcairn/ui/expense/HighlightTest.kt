package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests which parts of a text a search marks. */
class HighlightTest {
    /**
     * The marked parts of a text, in the order of the search's words.
     *
     * Throws no exceptions.
     *
     * @param text the shown text.
     * @param search what was searched for.
     * @return the marked pieces.
     */
    private fun marked(text: String, search: String): List<String> =
        highlighted(text, search, Color.Yellow).spanStyles.map { text.substring(it.start, it.end) }

    /**
     * A word is marked wherever it stands, ignoring capitals (LIST-6, COL-9).
     *
     * @throws AssertionError if a match is missed.
     */
    @Test
    fun list6_col9_eachMatchIsMarkedIgnoringCapitals() {
        assertEquals(listOf("di", "Di"), marked("wedding in Diu", "DI"))
        assertEquals(listOf("Swiggy"), marked("Swiggy order, dosa", "swiggy"))
    }

    /**
     * Each word of the search is marked by itself, and extra spaces mean nothing (LIST-6).
     *
     * @throws AssertionError if a word is missed.
     */
    @Test
    fun list6_eachWordIsMarkedAnywhere() {
        assertEquals(listOf("dosa", "order"), marked("Swiggy order, dosa", "  dosa   order "))
    }

    /**
     * The text itself is unchanged, and no search or no match marks nothing.
     *
     * @throws AssertionError if the text changes or something is marked.
     */
    @Test
    fun list6_ux2_theTextStaysAsItIs() {
        assertEquals("Made-up lunch", highlighted("Made-up lunch", "lunch", Color.Yellow).text)
        assertEquals(emptyList<String>(), marked("Made-up lunch", ""))
        assertEquals(emptyList<String>(), marked("Made-up lunch", "geyser"))
    }
}
