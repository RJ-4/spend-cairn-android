package io.github.rj_4.spendcairn.ui.home

import io.github.rj_4.spendcairn.data.SummaryPeriod
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the titles of the periods and the widths of the stones. */
class HomeLooksTest {
    /**
     * A month and a year are named, a week and a custom period show their dates, and "All time"
     * is not titled by its days.
     *
     * @throws AssertionError if a title differs.
     */
    @Test
    fun home1_theTitleSaysThePeriod() {
        val first = LocalDate.of(2026, 12, 1)
        val today = LocalDate.of(2026, 12, 29)

        assertEquals("December 2026", periodText(SummaryPeriod.CURRENT_MONTH, first, today))
        assertEquals("2026", periodText(SummaryPeriod.CURRENT_YEAR, LocalDate.of(2026, 1, 1), today))
        assertEquals(
            "28 Dec 2026 - 3 Jan 2027",
            periodText(SummaryPeriod.WEEK, LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3)),
        )
        assertEquals("1 Dec - 29 Dec 2026", periodText(SummaryPeriod.CUSTOM, first, today))
        assertEquals("1 Dec 2026", periodText(SummaryPeriod.CUSTOM, first, first))
        assertNull(periodText(SummaryPeriod.ALL_TIME, LocalDate.of(1900, 1, 1), today))
    }

    /**
     * Each kind of period that has an earlier one can be named by how far back it is. "All time"
     * and a custom period have none.
     *
     * @throws AssertionError if a name is missing or two are the same.
     */
    @Test
    fun home1_everyNamedPeriodCanSayHowFarBackItIs() {
        val names = SummaryPeriod.entries.mapNotNull(::agoText)

        assertEquals(3, names.toSet().size)
        assertNull(agoText(SummaryPeriod.CUSTOM))
        assertNull(agoText(SummaryPeriod.ALL_TIME))
        SummaryPeriod.entries.forEach { assertEquals(it.hasEarlier, agoText(it) != null) }
    }

    /**
     * The panel offers the current and the previous week, month and year, and then "All time".
     *
     * @throws AssertionError if one is missing or counts wrongly.
     */
    @Test
    fun home1_thePanelOffersTheCurrentAndThePreviousOfEach() {
        assertEquals(
            listOf(
                SummaryPeriod.WEEK to 0,
                SummaryPeriod.WEEK to 1,
                SummaryPeriod.CURRENT_MONTH to 0,
                SummaryPeriod.CURRENT_MONTH to 1,
                SummaryPeriod.CURRENT_YEAR to 0,
                SummaryPeriod.CURRENT_YEAR to 1,
                SummaryPeriod.ALL_TIME to 0,
            ),
            PeriodOption.entries.map { it.filter.period to it.filter.back },
        )
    }

    /**
     * A stone's width follows the square root of its amount, so that a small category stays
     * visible.
     *
     * @throws AssertionError if a width differs.
     */
    @Test
    fun home4_aStonesWidthFollowsTheSquareRootOfTheAmount() {
        val largest = BigDecimal("20500.00")

        assertEquals(1f, stonePart(largest, largest), 0.001f)
        assertEquals(0.5f, stonePart(BigDecimal("5125.00"), largest), 0.001f)
        assertTrue(stonePart(BigDecimal("0.01"), largest) > 0f)
        assertEquals(0f, stonePart(BigDecimal("0.00"), BigDecimal("0.00")), 0f)
    }
}
