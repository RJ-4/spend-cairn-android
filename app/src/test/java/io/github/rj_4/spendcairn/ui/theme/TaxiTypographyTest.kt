package io.github.rj_4.spendcairn.ui.theme

import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Keeps the text styles as in `designs/final/app.css`. */
class TaxiTypographyTest {
    /**
     * Checks that no text style adds space between letters, as the design has none.
     *
     * @throws AssertionError if a style keeps the letter spacing of Material.
     */
    @Test
    fun `no text style spaces the letters apart`() {
        val styles = with(TaxiTypography) {
            listOf(
                displayLarge, displayMedium, displaySmall,
                headlineLarge, headlineMedium, headlineSmall,
                titleLarge, titleMedium, titleSmall,
                bodyLarge, bodyMedium, bodySmall,
                labelLarge, labelMedium, labelSmall,
            )
        }

        assertEquals(List(styles.size) { 0.sp }, styles.map { it.letterSpacing })
    }

    /**
     * Checks that the two styles of a Material text field's label have line heights in the same
     * unit. Compose moves between them, and crashes on a mix of sp and em.
     *
     * @throws AssertionError if the units differ.
     */
    @Test
    fun `the label of a text field can move between its two sizes`() {
        assertEquals(TaxiTypography.bodyLarge.lineHeight.type, TaxiTypography.bodySmall.lineHeight.type)
    }
}
