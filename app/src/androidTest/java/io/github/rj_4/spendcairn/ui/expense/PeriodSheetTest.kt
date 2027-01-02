package io.github.rj_4.spendcairn.ui.expense

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.ui.screenWidth
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** The width in dp that the design is drawn for, and that many phones have. */
private const val DESIGN_WIDTH = 360

/** Tests the panel that chooses a period. It is a window of its own, so the whole screen is set. */
class PeriodSheetTest {
    /** Draws composables in an empty activity. */
    private val compose = createAndroidComposeRule<ComponentActivity>()

    /** The screen first, then the activity. */
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(screenWidth(DESIGN_WIDTH)).around(compose)

    /**
     * Each day of a week of the calendar is at least 48 dp wide and high (UX-1).
     *
     * @throws AssertionError if a day is smaller.
     */
    @Test
    fun ux1_theDaysOfTheCalendarAreBigEnoughAt360Dp() {
        val today = LocalDate.of(2026, 12, 23)
        compose.setContent {
            TaxiTheme {
                PeriodSheet(
                    selected = PeriodChoice.Custom(today, today),
                    kinds = PeriodKind.entries,
                    years = listOf(today.year),
                    today = today,
                    onChoose = {},
                    onDismiss = {},
                )
            }
        }

        // From Monday to Sunday.
        (7..13).forEach {
            compose.onNodeWithContentDescription("$it December 2026")
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
    }
}
