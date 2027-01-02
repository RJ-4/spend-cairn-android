package io.github.rj_4.spendcairn.ui.expense

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val TODAY = LocalDate.of(2026, 12, 29)

/** Tests the periods that Home, the list and Collections choose from. */
class PeriodTest {
    /**
     * A month and a year are named, custom days show their dates, and "All time" is not titled by
     * its days.
     *
     * @throws AssertionError if a title differs.
     */
    @Test
    fun home1_list1_theTitleSaysThePeriod() {
        val first = LocalDate.of(2026, 12, 1)

        assertEquals("December 2026", periodDays(PeriodKind.MONTH, first, TODAY))
        assertEquals("2026", periodDays(PeriodKind.YEAR, first, TODAY))
        assertEquals("1 Dec - 29 Dec 2026", periodDays(PeriodKind.CUSTOM, first, TODAY))
        assertNull(periodDays(PeriodKind.ALL_TIME, first, TODAY))
    }

    /**
     * What the panel marks counts back to the same period.
     *
     * @throws AssertionError if the choice or the count differs.
     */
    @Test
    fun home1_list1_aChoiceAndItsCountAgree() {
        val month = periodChoice(PeriodKind.MONTH, 14, null, null, TODAY)
        val year = periodChoice(PeriodKind.YEAR, 2, null, null, TODAY)
        val custom = periodChoice(PeriodKind.CUSTOM, 0, TODAY, TODAY, TODAY)

        assertEquals(PeriodChoice.Month(YearMonth.of(2025, 10)), month)
        assertEquals(PeriodChoice.Year(2024), year)
        assertEquals(PeriodChoice.Custom(TODAY, TODAY), custom)
        assertEquals(PeriodChoice.AllTime, periodChoice(PeriodKind.ALL_TIME, 0, null, null, TODAY))
        assertEquals(listOf(14, 2, 0, 0), listOf(month, year, custom, PeriodChoice.AllTime).map { it.back(TODAY) })
        assertEquals(0, PeriodChoice.Month(YearMonth.of(2027, 1)).back(TODAY))
    }

    /**
     * The Year list shows ten years, and further back when an older one is shown.
     *
     * @throws AssertionError if a year is missing.
     */
    @Test
    fun list1_theYearListReachesTheShownYear() {
        assertEquals((2017..2026).toList(), recentYears(TODAY, PeriodChoice.AllTime))
        assertEquals((2010..2026).toList(), recentYears(TODAY, PeriodChoice.Year(2010)))
    }

    /**
     * The first tap chooses a first day and a later one the last day. Any other tap starts again.
     *
     * @throws AssertionError if the days differ.
     */
    @Test
    fun list1_tapsInTheCalendarChooseTheDays() {
        val first = LocalDate.of(2026, 11, 20)
        val later = first.plusDays(3)

        assertEquals(first to null, pickDay(null, null, first))
        assertEquals(first to later, pickDay(first, null, later))
        assertEquals(first to first, pickDay(first, null, first))
        assertEquals(first to null, pickDay(later, null, first))
        assertEquals(later to null, pickDay(first, first, later))
    }
}
