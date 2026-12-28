package io.github.rj_4.spendcairn.ui.expenseform

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests how a typed amount is shown, and where the cursor is then. A wrong place crashes. */
class RupeesTest {
    /**
     * Shows a typed text.
     *
     * Throws no exceptions.
     *
     * @param typed the text of the field.
     * @return what is shown, with the places of the cursor.
     */
    private fun show(typed: String) = Rupees(SpanStyle(), empty = "0").filter(AnnotatedString(typed))

    /**
     * MON-9: the sign and Indian grouping show, while the text of the field stays as typed.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `MON-9 a typed amount is shown with the sign and Indian grouping`() {
        val shown = mapOf(
            "" to "₹0",
            "5" to "₹5",
            "1234567" to "₹12,34,567",
            "100000000.5" to "₹10,00,00,000.5",
            "1234." to "₹1,234.",
            // Commas that were typed or pasted, and words, stay as they are.
            "12,50" to "₹12,50",
            "a1234" to "₹a1234",
        )

        shown.forEach { (typed, expected) -> assertEquals(expected, show(typed).text.text) }
    }

    /**
     * MON-9: every place in the typed text has its place in the shown one, and comes back.
     *
     * @throws AssertionError if the form does not do this.
     */
    @Test
    fun `MON-9 the cursor keeps its place among the added commas`() {
        listOf("", "5", "1234567.25", "12,50").forEach { typed ->
            val shown = show(typed)
            val places = (0..typed.length).map(shown.offsetMapping::originalToTransformed)
            val back = (0..shown.text.length).map(shown.offsetMapping::transformedToOriginal)

            assertEquals(places.sorted(), places)
            assertEquals((0..typed.length).toList(), places.map(shown.offsetMapping::transformedToOriginal))
            assertEquals(back.sorted(), back)
            assertEquals(typed.length, back.last())
            assertEquals(true, places.all { it in 0..shown.text.length })
        }
    }
}
