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
}
