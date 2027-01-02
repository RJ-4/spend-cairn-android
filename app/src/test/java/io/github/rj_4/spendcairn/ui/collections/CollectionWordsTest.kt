package io.github.rj_4.spendcairn.ui.collections

import io.github.rj_4.spendcairn.ui.expense.PeriodChoice
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests how the dates of a collection are written and which years the panel offers. */
class CollectionWordsTest {
    /**
     * The usual year is left out, a month is written once, and another year is written.
     *
     * @throws AssertionError if a text differs.
     */
    @Test
    fun col7_datesLeaveTheUsualYearOut() {
        fun text(first: String, last: String, year: Int = 2026) =
            collectionDates(LocalDate.parse(first), LocalDate.parse(last), year)

        assertEquals("12 Oct - 23 Nov", text("2026-10-12", "2026-11-23"))
        assertEquals("3 - 28 Nov", text("2025-11-03", "2025-11-28", 2025))
        assertEquals("3 - 28 Nov 2025", text("2025-11-03", "2025-11-28"))
        assertEquals("12 Dec 2025 - 19 Aug", text("2025-12-12", "2026-08-19"))
        assertEquals("30 Dec 2024 - 2 Jan", text("2024-12-30", "2025-01-02", 2025))
        assertEquals("30 Dec 2024 - 2 Jan 2025", text("2024-12-30", "2025-01-02"))
        assertEquals("3 Nov", text("2026-11-03", "2026-11-03"))
    }

    /**
     * The panel offers the server's years, oldest first, with the shown one, and the current year
     * when there are none.
     *
     * @throws AssertionError if other years are offered.
     */
    @Test
    fun col5_theYearsAreTheServers() {
        val today = LocalDate.of(2026, 12, 23)

        assertEquals(
            listOf(2025, 2026),
            offeredYears(listOf(2026, 2025), PeriodChoice.AllTime, today),
        )
        assertEquals(listOf(2023, 2025), offeredYears(listOf(2025), PeriodChoice.Year(2023), today))
        assertEquals(listOf(2026), offeredYears(emptyList(), PeriodChoice.AllTime, today))
    }
}
