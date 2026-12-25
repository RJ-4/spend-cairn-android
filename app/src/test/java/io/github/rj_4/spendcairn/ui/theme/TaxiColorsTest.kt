package io.github.rj_4.spendcairn.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** Keeps the window colour that Android draws before Compose starts equal to the theme. */
class TaxiColorsTest {
    /**
     * Reads the `bg` colour from a resource file.
     *
     * @param folder resource folder, for example `values`.
     * @return the colour as `#RRGGBB` in upper case.
     * @throws java.io.IOException if the file cannot be read.
     * @throws NullPointerException if the file has no colour named `bg`.
     */
    private fun windowColour(folder: String): String =
        Regex("""<color name="bg">(#[0-9A-Fa-f]{6})</color>""")
            .find(File("src/main/res/$folder/colors.xml").readText())!!
            .groupValues[1]
            .uppercase()

    /**
     * Writes a Compose colour the way resource files do.
     *
     * Throws no exceptions.
     *
     * @return the colour as `#RRGGBB`.
     */
    private fun Color.hex(): String = "#%06X".format(toArgb() and 0xFFFFFF)

    /**
     * Checks that the light window colour is the page colour.
     *
     * @throws AssertionError if the two differ.
     */
    @Test
    fun `UX-1 the light window colour is the page colour`() {
        assertEquals(LightTaxiColors.bg.hex(), windowColour("values"))
    }

    /**
     * Checks that the dark window colour is the page colour.
     *
     * @throws AssertionError if the two differ.
     */
    @Test
    fun `UX-1 the dark window colour is the page colour`() {
        assertEquals(DarkTaxiColors.bg.hex(), windowColour("values-night"))
    }
}
