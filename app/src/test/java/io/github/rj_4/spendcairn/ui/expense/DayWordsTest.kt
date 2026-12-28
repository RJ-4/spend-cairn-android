package io.github.rj_4.spendcairn.ui.expense

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests how days go to the date pickers and back. */
class DayWordsTest {
    /**
     * The date picker's moments and the dates turn into each other, in UTC.
     *
     * @throws AssertionError if a date moves.
     */
    @Test
    fun list1_datesGoToThePickerAndBackUnchanged() {
        val today = LocalDate.of(2026, 12, 23)

        assertEquals(0L, LocalDate.of(1970, 1, 1).toPickerMillis())
        assertEquals(today, dateFromPicker(today.toPickerMillis()))
        assertEquals(today, dateFromPicker(today.toPickerMillis() + 86_399_999))
        assertEquals(LocalDate.of(1900, 1, 1), dateFromPicker(LocalDate.of(1900, 1, 1).toPickerMillis()))
    }
}
