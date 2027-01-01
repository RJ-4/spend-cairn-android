package io.github.rj_4.spendcairn.ui.analysis

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests how the Compare tab writes what the server sent. */
class CompareWordsTest {
    /**
     * A change has a sign in front, so that colour is never needed.
     *
     * @throws AssertionError if a sign is wrong.
     */
    @Test
    fun `UX-2 MON-9 a change has its sign`() {
        assertEquals("+₹14,233.50", changeText(BigDecimal("14233.50")))
        assertEquals("-₹325.50", changeText(BigDecimal("-325.50")))
        assertEquals("₹0", changeText(BigDecimal("0.00")))
    }

    /**
     * A percentage that went up gets a "+", and the server's digits stay.
     *
     * @throws AssertionError if a text differs.
     */
    @Test
    fun `ANA-5 a percentage has its sign`() {
        assertEquals("+365.6%", percentageText("365.6"))
        assertEquals("-100.0%", percentageText("-100.0"))
        assertEquals("0.0%", percentageText("0.0"))
    }

    /**
     * The other month has its year only when that differs.
     *
     * @throws AssertionError if a text differs.
     */
    @Test
    fun `ANA-3 the other month is named`() {
        val december = YearMonth.of(2026, 12)
        assertEquals("With November", withText(YearMonth.of(2026, 11), december))
        assertEquals("With December 2025", withText(YearMonth.of(2025, 12), december))
        assertEquals("With December 2025", withText(YearMonth.of(2025, 12), YearMonth.of(2026, 1)))
    }

    /**
     * Columns of the same month of two years are told apart by the years.
     *
     * @throws AssertionError if a title differs.
     */
    @Test
    fun `ANA-3 the columns are named`() {
        val december = YearMonth.of(2026, 12)
        assertEquals("Nov", columnText(YearMonth.of(2026, 11), december))
        assertEquals("Dec 2025", columnText(YearMonth.of(2025, 12), december))
        assertEquals("Dec 2026", columnText(december, YearMonth.of(2025, 12)))
    }

    /**
     * The days are those of the server, with the years when they differ.
     *
     * @throws AssertionError if a text differs.
     */
    @Test
    fun `ANA-4 the compared days are written`() {
        assertEquals(
            "1-31 Mar compared with 1-28 Feb",
            compared("2026-03-01", "2026-03-31", "2026-02-01", "2026-02-28"),
        )
        assertEquals(
            "1 Dec compared with 1 Nov",
            compared("2026-12-01", "2026-12-01", "2026-11-01", "2026-11-01"),
        )
        assertEquals(
            "1-23 Dec 2026 compared with 1-23 Dec 2025",
            compared("2026-12-01", "2026-12-23", "2025-12-01", "2025-12-23"),
        )
    }

    /**
     * [comparedText] of dates written as text.
     *
     * Throws no exceptions.
     *
     * @param from first day.
     * @param to last day.
     * @param withFrom first day of the other month.
     * @param withTo its last day.
     * @return the text.
     */
    private fun compared(from: String, to: String, withFrom: String, withTo: String) = comparedText(
        LocalDate.parse(from),
        LocalDate.parse(to),
        LocalDate.parse(withFrom),
        LocalDate.parse(withTo),
    )
}
