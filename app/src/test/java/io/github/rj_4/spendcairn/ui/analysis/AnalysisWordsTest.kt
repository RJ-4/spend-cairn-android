package io.github.rj_4.spendcairn.ui.analysis

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the words and the bar lengths of the Analysis screen. */
class AnalysisWordsTest {
    /**
     * The month is written once for days of one month.
     *
     * @throws AssertionError if the days are written differently.
     */
    @Test
    fun `ANA-1 the days of the period are written as in the design`() {
        val first = LocalDate.of(2026, 12, 1)
        assertEquals("1-23 Dec 2026", spanText(first, LocalDate.of(2026, 12, 23)))
        assertEquals("1 Dec 2026", spanText(first, first))
        assertEquals("1 Apr - 1 Dec 2026", spanText(LocalDate.of(2026, 4, 1), first))
        assertEquals("1 Dec 2025 - 1 Dec 2026", spanText(LocalDate.of(2025, 12, 1), first))
    }

    /**
     * A bar is as long as the server's percentage, and never longer than the line.
     *
     * @throws AssertionError if a length is wrong.
     */
    @Test
    fun `ANA-1 a bar follows the server's percentage`() {
        assertEquals(0.373f, barPart("37.3"), 0.0001f)
        assertEquals(1f, barPart("100.1"), 0f)
        assertEquals(0f, barPart("nothing"), 0f)
    }
}
