package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests how amounts are shown, read from a field, and converted to and from the API's text. */
class AmountsTest {
    /**
     * Checks that a text is read as an amount. It compares with `compareTo`, so that 500 and 500.00
     * are the same.
     *
     * @param expected the amount, as plain digits.
     * @param text what was typed or pasted.
     * @throws AssertionError if the text is refused or read as another amount.
     */
    private fun assertRead(expected: String, text: String) {
        val input = readAmount(text)
        assertTrue("\"$text\" gave $input", input is AmountInput.Valid)
        val amount = (input as AmountInput.Valid).amount
        assertEquals("\"$text\" gave $amount", 0, BigDecimal(expected).compareTo(amount))
    }

    /**
     * Checks that every one of the texts is refused for the same reason.
     *
     * @param problem the expected reason.
     * @param texts what was typed or pasted.
     * @throws AssertionError if a text is accepted or refused for another reason.
     */
    private fun assertRefused(problem: AmountProblem, vararg texts: String) {
        for (text in texts) {
            assertEquals("\"$text\"", AmountInput.Refused(problem), readAmount(text))
        }
    }

    /**
     * Checks the rupee sign, the grouping and that zero paise are hidden.
     *
     * @throws AssertionError if an amount is shown wrongly.
     */
    @Test
    fun `MON-9 amounts are shown with Indian digit grouping`() {
        val cases = listOf(
            "0" to "₹0",
            "0.00" to "₹0",
            "0.01" to "₹0.01",
            "0.5" to "₹0.50",
            "999" to "₹999",
            "1000" to "₹1,000",
            "12345.00" to "₹12,345",
            "100000" to "₹1,00,000",
            "123456.50" to "₹1,23,456.50",
            "10.500" to "₹10.50",
            "100000000" to "₹10,00,00,000",
            // An exponent, as a sum or a scale change can leave it.
            "1E+8" to "₹10,00,00,000",
            // A total, far above the limit of one expense and beyond what a Double holds exactly.
            "1234567890123456789.01" to "₹12,34,56,78,90,12,34,56,789.01",
        )
        for ((amount, shown) in cases) {
            assertEquals(amount, shown, formatAmount(BigDecimal(amount)))
        }
    }

    /**
     * Checks that showing an amount never rounds it, and that there is no negative amount.
     *
     * @throws AssertionError if such an amount is shown.
     */
    @Test
    fun `MON-9 an amount that cannot be shown exactly is not shown`() {
        for (amount in listOf("0.001", "10.005", "99.999")) {
            assertThrows(ArithmeticException::class.java) { formatAmount(BigDecimal(amount)) }
        }
        assertThrows(IllegalArgumentException::class.java) { formatAmount(BigDecimal("-100")) }
    }

    /**
     * Checks the amounts that the plan names, typed with and without sign and commas.
     *
     * @throws AssertionError if one is read wrongly.
     */
    @Test
    fun `MON-9 typed amounts are read exactly`() {
        assertRead("0", "0")
        assertRead("0", "₹0")
        assertRead("0.01", "0.01")
        assertRead("500.5", "500.5")
        assertRead("123456.50", "123456.50")
        assertRead("123456.50", "1,23,456.50")
        assertRead("100000000", "100000000")
        assertRead("100000000", "10,00,00,000.00")
    }

    /**
     * Checks what pasted text may have around and between the digits.
     *
     * @throws AssertionError if one is refused or read wrongly.
     */
    @Test
    fun `MON-9 pasted text may have spaces, a rupee sign and commas`() {
        assertRead("123456.50", "₹1,23,456.50")
        assertRead("100000000", "  ₹10,00,00,000  ")
        assertRead("500", "\t500\n")
        // No-break spaces.
        assertRead("500", "\u00A0₹500\u00A0")
        // Commas as in other countries.
        assertRead("100000", "100,000")
    }

    /**
     * Checks that a field with nothing in it is told apart from a wrong one.
     *
     * @throws AssertionError if it is read as something else.
     */
    @Test
    fun `an empty field has no amount`() {
        assertRefused(AmountProblem.EMPTY, "", "   ", "\n", "\u00A0")
    }

    /**
     * Checks that signs, exponents, words, spaces inside and digits of other scripts are refused.
     *
     * @throws AssertionError if one is accepted or refused for another reason.
     */
    @Test
    fun `MON-9 pasted text that is not an amount is refused`() {
        assertRefused(
            AmountProblem.NOT_AN_AMOUNT,
            "Rs. 500",
            "Rs.500",
            "INR 500",
            "500 rupees",
            "500/-",
            "-5",
            "+5",
            "₹-5",
            "1e5",
            "1E+3",
            "₹",
            "₹₹5",
            "500₹",
            "₹ 500",
            "5 000",
            ",500",
            ".50",
            "5.",
            "1.2.3",
            "10.0,5",
            // Devanagari and full-width digits.
            "\u096B\u0966\u0966",
            "\uFF11\uFF12\uFF13",
        )
    }

    /**
     * Checks that a third decimal is refused, also a zero.
     *
     * @throws AssertionError if one is accepted or refused for another reason.
     */
    @Test
    fun `MON-8 more than 2 decimals are refused`() {
        assertRefused(AmountProblem.TOO_MANY_DECIMALS, "0.001", "10.005", "10.500", "₹1,000.999")
    }

    /**
     * Checks the largest amount of one expense.
     *
     * @throws AssertionError if a larger one is accepted or refused for another reason.
     */
    @Test
    fun `MON-8 more than the largest amount of an expense is refused`() {
        assertRefused(
            AmountProblem.TOO_LARGE,
            "100000000.01",
            "₹10,00,00,001",
            "99999999999999999999",
        )
    }

    /**
     * Checks the text that goes into a request.
     *
     * @throws AssertionError if it is not plain digits with 2 decimals, or an amount is rounded.
     */
    @Test
    fun `MON-8 the API gets plain digits with 2 decimals`() {
        val cases = listOf(
            "0" to "0.00",
            "0.01" to "0.01",
            "500.5" to "500.50",
            "1E+8" to "100000000.00",
            "123456.500" to "123456.50",
        )
        for ((amount, text) in cases) {
            assertEquals(amount, text, amountToApi(BigDecimal(amount)))
        }
        assertThrows(ArithmeticException::class.java) { amountToApi(BigDecimal("1.005")) }
        assertThrows(IllegalArgumentException::class.java) { amountToApi(BigDecimal("-0.01")) }
    }

    /**
     * Checks that the server's amounts are read without loss.
     *
     * @throws AssertionError if one is read wrongly.
     */
    @Test
    fun `MON-8 amounts of the API are read exactly`() {
        for (text in listOf("0.00", "0.01", "500.50", "500", "12345678901234567890.12")) {
            val amount = amountFromApi(text)
            assertTrue(text, amount != null && amount.compareTo(BigDecimal(text)) == 0)
        }
    }

    /**
     * Checks that a text that the API never sends is not taken as an amount.
     *
     * @throws AssertionError if one is read.
     */
    @Test
    fun `MON-8 text in another form is not an amount of the API`() {
        val texts = listOf("", " 1.00", "-1.00", "1e5", "1,000.00", "1.005", "₹1", "NaN", "5.")
        for (text in texts) {
            assertNull(text, amountFromApi(text))
        }
    }

    /**
     * Checks that a shown amount can be typed or pasted back, up to the largest one.
     *
     * @throws AssertionError if it is read as another amount.
     */
    @Test
    fun `MON-9 a shown amount can be pasted back`() {
        for (amount in listOf("0", "0.01", "999.99", "123456.50", "100000000")) {
            assertRead(amount, formatAmount(BigDecimal(amount)))
        }
    }
}
