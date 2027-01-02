package io.github.rj_4.spendcairn.ui.home

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the widths of the stones. */
class HomeLooksTest {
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
