package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** A made-up stored expense with notes, a shared part and a category. */
private val STORED = madeUpExpense().copy(
    notes = "Made-up note",
    expectedBackAmount = BigDecimal("200.00"),
    repaymentStatus = RepaymentStatus.PENDING,
    category = Category.DINING,
    version = 3,
)

/** What an unchanged form of [STORED] holds, with its amounts written without paise. */
private val UNCHANGED = NewExpense(
    id = STORED.id,
    date = STORED.date,
    description = STORED.description,
    paymentMode = STORED.paymentMode,
    billAmount = BigDecimal("500"),
    notes = STORED.notes,
    paidAmount = BigDecimal("500"),
    expectedBackAmount = BigDecimal("200"),
    repaymentStatus = STORED.repaymentStatus,
    category = STORED.category,
)

/** Tests the edit that is made from a form, the filter of the list and the date in India. */
class ExpensesTest {
    /**
     * A form that changes nothing sends the version alone, so that no unchanged category becomes
     * the user's choice.
     *
     * @throws AssertionError if a field counts as changed.
     */
    @Test
    fun `CAT-1 an unchanged form sends no field, and amounts are compared by value`() {
        assertEquals(ExpenseEdit(version = 3), STORED.editTo(UNCHANGED))
    }

    /**
     * Collections are sent only when the chosen ones differ, also when none are left.
     *
     * @throws AssertionError if unchanged ones are sent, or a change is not.
     */
    @Test
    fun `COL-12 an edit sends the collections only when they changed`() {
        val stored = STORED.copy(
            collections = listOf(CollectionRef("a", "Made-up trip"), CollectionRef("b", "Repairs")),
        )

        assertNull(stored.editTo(UNCHANGED).collectionIds)
        assertNull(stored.editTo(UNCHANGED.copy(collectionIds = listOf("b", "a"))).collectionIds)
        assertEquals(
            listOf("a"),
            stored.editTo(UNCHANGED.copy(collectionIds = listOf("a"))).collectionIds,
        )
        assertEquals(
            emptyList<String>(),
            stored.editTo(UNCHANGED.copy(collectionIds = emptyList())).collectionIds,
        )
    }

    /**
     * Every changed field is in the edit.
     *
     * @throws AssertionError if one is missing.
     */
    @Test
    fun `EXP-6 every field can be edited`() {
        val changed = NewExpense(
            id = STORED.id,
            date = LocalDate.of(2026, 12, 20),
            description = "Another made-up text",
            paymentMode = PaymentMode.CASH,
            billAmount = BigDecimal("600"),
            notes = "Another note",
            paidAmount = BigDecimal("550"),
            expectedBackAmount = BigDecimal("100"),
            repaymentStatus = RepaymentStatus.RECEIVED,
            category = Category.TRAVEL,
        )

        assertEquals(
            ExpenseEdit(
                version = 3,
                date = LocalDate.of(2026, 12, 20),
                description = "Another made-up text",
                notes = "Another note",
                paymentMode = PaymentMode.CASH,
                billAmount = BigDecimal("600"),
                paidAmount = BigDecimal("550"),
                expectedBackAmount = BigDecimal("100"),
                repaymentStatus = RepaymentStatus.RECEIVED,
                category = Category.TRAVEL,
            ),
            STORED.editTo(changed),
        )
    }

    /**
     * Removed notes are sent as an empty text, and an expense without notes stays without.
     *
     * @throws AssertionError if the notes are kept or sent without a change.
     */
    @Test
    fun `EXP-6 removed notes are sent as an empty text`() {
        assertEquals(ExpenseEdit(3, notes = ""), STORED.editTo(UNCHANGED.copy(notes = null)))
        assertEquals(ExpenseEdit(3, notes = ""), STORED.editTo(UNCHANGED.copy(notes = "")))
        assertEquals(
            ExpenseEdit(3),
            STORED.copy(notes = null).editTo(UNCHANGED.copy(notes = "")),
        )
    }

    /**
     * A value that the form leaves out stays as stored.
     *
     * @throws AssertionError if it counts as changed.
     */
    @Test
    fun `EXP-6 a value that the form does not give stays`() {
        val values = UNCHANGED.copy(
            paidAmount = null,
            expectedBackAmount = null,
            repaymentStatus = null,
            category = null,
        )

        assertEquals(ExpenseEdit(3), STORED.editTo(values))
    }

    /**
     * Only a custom period has dates, and it has both.
     *
     * @throws AssertionError if a wrong filter can be made.
     */
    @Test
    fun `LIST-1 only a custom period has dates, and it has both`() {
        val day = LocalDate.of(2026, 12, 1)

        assertEquals(ListPeriod.CURRENT_MONTH, ExpenseFilter().period)
        ExpenseFilter(ListPeriod.CUSTOM, from = day, to = day)
        for (wrong in listOf<() -> Unit>(
            { ExpenseFilter(ListPeriod.CUSTOM) },
            { ExpenseFilter(ListPeriod.CUSTOM, from = day) },
            { ExpenseFilter(ListPeriod.CUSTOM, to = day) },
            { ExpenseFilter(ListPeriod.CURRENT_MONTH, from = day) },
            { ExpenseFilter(ListPeriod.CURRENT_MONTH, to = day) },
        )) {
            assertThrows(IllegalArgumentException::class.java) { wrong() }
        }
    }

    /**
     * Only a month or year counts back, never forward, and the list asks for no "previous"
     * period by name.
     *
     * @throws AssertionError if a wrong filter can be made.
     */
    @Test
    fun `LIST-1 only a month or a year counts back`() {
        ExpenseFilter(back = 2)
        ExpenseFilter(ListPeriod.CURRENT_YEAR, back = 2)
        for (wrong in listOf<() -> Unit>(
            { ExpenseFilter(back = -1) },
            { ExpenseFilter(ListPeriod.ALL_TIME, back = 1) },
            { ExpenseFilter(ListPeriod.PREVIOUS_MONTH) },
            { ExpenseFilter(ListPeriod.LAST_YEAR) },
        )) {
            assertThrows(IllegalArgumentException::class.java) { wrong() }
        }
    }

    /**
     * The date is India's, also when the clock is in another time zone.
     *
     * @throws AssertionError if the day is wrong around midnight in India.
     */
    @Test
    fun `EXP-1 today is the date in India`() {
        /**
         * The date in India at a moment, asked with a clock of another time zone.
         *
         * Throws no exceptions.
         *
         * @param moment the moment, as UTC.
         * @return the date.
         */
        fun at(moment: String) = todayInIndia(
            Clock.fixed(Instant.parse(moment), ZoneId.of("America/New_York")),
        )

        assertEquals(LocalDate.of(2026, 12, 23), at("2026-12-23T18:29:59Z"))
        assertEquals(LocalDate.of(2026, 12, 24), at("2026-12-23T18:30:00Z"))
    }
}
