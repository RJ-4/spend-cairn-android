package io.github.rj_4.spendcairn.ui.expense

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.ui.theme.LightTaxiColors
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Tests that the badge of every category draws its icon. Unit tests cannot read the drawables. */
class CategoryBadgeTest {
    /** Draws composables in an empty activity. */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    /**
     * Every badge has ink in it, which only the icon draws.
     *
     * @throws AssertionError if a badge has no icon.
     */
    @Test
    fun cat1_everyCategoryHasABadgeWithItsIcon() {
        rule.setContent {
            TaxiTheme(dark = false) {
                Column {
                    Category.entries.forEach { CategoryBadge(it, Modifier.testTag(it.name)) }
                }
            }
        }

        val ink = LightTaxiColors.ink.toArgb()
        Category.entries.forEach {
            val bitmap = rule.onNodeWithTag(it.name).captureToImage().asAndroidBitmap()
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            assertTrue("$it has no icon", pixels.count { pixel -> pixel == ink } > 0)
        }
    }
}
