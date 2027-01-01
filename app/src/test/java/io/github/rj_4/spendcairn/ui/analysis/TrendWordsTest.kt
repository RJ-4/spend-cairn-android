package io.github.rj_4.spendcairn.ui.analysis

import java.math.BigDecimal
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the short amounts, shades, bar lengths and calendar places of the Trend tab. */
class TrendWordsTest {
    /**
     * An amount is shortened with one decimal, rounded half up, and moves to the next unit when
     * the rounded number reaches it.
     *
     * @throws AssertionError if a text differs.
     */
    @Test
    fun `ANA-2 amounts are shortened for the calendar`() {
        mapOf(
            "0.00" to "0",
            "0.40" to "<1",
            "0.50" to "1",
            "518.00" to "518",
            "523.50" to "524",
            "999.49" to "999",
            "999.50" to "1k",
            "1000.00" to "1k",
            "1500.00" to "1.5k",
            "1250.00" to "1.3k",
            "1249.99" to "1.2k",
            "12500.00" to "12.5k",
            "18000.00" to "18k",
            "99949.99" to "99.9k",
            "99950.00" to "1L",
            "150000.00" to "1.5L",
            "9995000.00" to "1Cr",
            "25000000.00" to "2.5Cr",
            "1234567890.00" to "123.5Cr",
        ).forEach { (amount, short) ->
            assertEquals(amount, short, shortAmount(BigDecimal(amount)))
        }
    }

    /**
     * The shades start at the same amounts as in the design.
     *
     * @throws AssertionError if a step differs.
     */
    @Test
    fun `ANA-2 a day is shaded by its amount`() {
        mapOf(
            "0.00" to 0,
            "0.01" to 1,
            "499.99" to 1,
            "500.00" to 2,
            "1499.99" to 2,
            "1500.00" to 3,
            "4999.99" to 3,
            "5000.00" to 4,
        ).forEach { (amount, step) ->
            assertEquals(amount, step, shadeStep(BigDecimal(amount)))
        }
    }

    /**
     * The largest month fills the line, and a year without expenses draws nothing.
     *
     * @throws AssertionError if a length differs.
     */
    @Test
    fun `ANA-2 a bar is as long as its part of the largest month`() {
        assertEquals(1f, monthPart(BigDecimal("500"), BigDecimal("500.00")))
        assertEquals(0.25f, monthPart(BigDecimal("125"), BigDecimal("500")))
        assertEquals(0f, monthPart(BigDecimal.ZERO, BigDecimal.ZERO))
    }

    /**
     * Weeks start on Monday.
     *
     * @throws AssertionError if a month starts in another place.
     */
    @Test
    fun `ANA-2 the calendar starts its weeks on Monday`() {
        assertEquals(1, daysBefore(YearMonth.of(2026, 12)))
        assertEquals(0, daysBefore(YearMonth.of(2026, 6)))
        assertEquals(6, daysBefore(YearMonth.of(2026, 2)))
    }
}
