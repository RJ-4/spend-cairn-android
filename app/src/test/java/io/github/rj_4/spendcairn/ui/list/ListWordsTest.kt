package io.github.rj_4.spendcairn.ui.list

import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ListPeriod
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests how the list writes dates and names. */
class ListWordsTest {
    private val today = LocalDate.of(2026, 12, 23)

    /**
     * Every period that the list offers has its own name, and there is no week (LIST-1).
     *
     * @throws AssertionError if a name is missing or used twice.
     */
    @Test
    fun list1_everyPeriodHasItsName() {
        assertEquals(
            listOf(
                R.string.period_today,
                R.string.period_current_month,
                R.string.period_current_year,
                R.string.period_last_year,
                R.string.period_last_12_months,
                R.string.period_current_financial_year,
                R.string.period_last_financial_year,
                R.string.period_custom,
            ),
            ListPeriod.entries.map { it.label },
        )
    }

    /**
     * A day of another year says its year, because a list can span two of them.
     *
     * @throws AssertionError if the month is written differently.
     */
    @Test
    fun list4_aDayOfAnotherYearSaysTheYear() {
        assertEquals("Dec", monthText(LocalDate.of(2026, 12, 1), today))
        assertEquals("Sep", monthText(LocalDate.of(2026, 9, 1), today))
        assertEquals("Dec 2025", monthText(LocalDate.of(2025, 12, 31), today))
        assertEquals("Wed", weekdayText(today))
    }

    /**
     * Custom dates are written with the year once, if both have the same one.
     *
     * @throws AssertionError if a range is written differently.
     */
    @Test
    fun list1_customDatesAreWritten() {
        assertEquals("1 Apr - 23 Dec 2026", datesText(LocalDate.of(2026, 4, 1), today))
        assertEquals("30 Dec 2025 - 23 Dec 2026", datesText(LocalDate.of(2025, 12, 30), today))
        assertEquals("23 Dec 2026", datesText(today, today))
    }

    /**
     * The date picker's moments and the dates turn into each other, in UTC.
     *
     * @throws AssertionError if a date moves.
     */
    @Test
    fun list1_datesGoToThePickerAndBackUnchanged() {
        assertEquals(0L, LocalDate.of(1970, 1, 1).toPickerMillis())
        assertEquals(today, dateFromPicker(today.toPickerMillis()))
        assertEquals(today, dateFromPicker(today.toPickerMillis() + 86_399_999))
        assertEquals(LocalDate.of(1900, 1, 1), dateFromPicker(LocalDate.of(1900, 1, 1).toPickerMillis()))
    }

    /**
     * The avatar shows the first character of the name.
     *
     * @throws AssertionError if another letter shows.
     */
    @Test
    fun auth6_theAvatarShowsTheFirstLetterOfTheName() {
        assertEquals("A", initialOf("Asha Rao"))
        assertEquals("R", initialOf("  ravi"))
        assertEquals("?", initialOf("  "))
        // A character of two UTF-16 units stays whole.
        assertEquals("\uD835\uDD38", initialOf("\uD835\uDD38sha"))
    }
}
