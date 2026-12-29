package io.github.rj_4.spendcairn.ui.expense

import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.PaymentMode
import io.github.rj_4.spendcairn.ui.theme.LightTaxiColors
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests how categories and payment modes are named and drawn. */
class ExpenseLooksTest {
    /**
     * Each category has its own name and icon, so that two never look the same.
     *
     * @throws AssertionError if two share one.
     */
    @Test
    fun `UX-2 every category and payment mode has its own name and icon`() {
        val categories = Category.entries.size

        assertEquals(categories, Category.entries.map { it.label }.distinct().size)
        assertEquals(categories, Category.entries.map { it.icon }.distinct().size)
        assertEquals(PaymentMode.entries.size, PaymentMode.entries.map { it.label }.distinct().size)
    }

    /**
     * The screens show the categories in the order of the enum, and Education follows Insurance.
     *
     * @throws AssertionError if it is elsewhere.
     */
    @Test
    fun `CAT-1 Education comes directly after Insurance`() {
        val after = Category.entries[Category.INSURANCE.ordinal + 1]

        assertEquals(Category.EDUCATION, after)
    }

    /**
     * The stone colours are those of `TONE` in the design, with Insurance in the second and Education in
     * the third.
     *
     * @throws AssertionError if a category has another colour.
     */
    @Test
    fun `the categories have the stone colours of the design`() {
        val colors = LightTaxiColors
        val expected = mapOf(
            Category.OTHER_HOUSEHOLD to colors.s1,
            Category.TAX_PAYMENTS to colors.s2,
            Category.GROCERIES to colors.s3,
            Category.DINING to colors.s4,
            Category.BILLS_RECHARGES to colors.s1,
            Category.FUEL_TRANSPORT to colors.s5,
            Category.SHOPPING to colors.s2,
            Category.HEALTH to colors.s3,
            Category.TRAVEL to colors.s4,
            Category.OTHER to colors.s5,
            Category.ENTERTAINMENT to colors.s1,
            Category.INSURANCE to colors.s2,
            Category.EDUCATION to colors.s3,
        )

        assertEquals(expected, Category.entries.associateWith { it.tone(colors) })
    }
}
