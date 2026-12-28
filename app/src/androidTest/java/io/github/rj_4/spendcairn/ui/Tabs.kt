package io.github.rj_4.spendcairn.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick

/** The title of the expense list, and not the tab of the bottom bar with the same word. */
val listTitle: SemanticsMatcher =
    hasText("Expenses") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

/**
 * A screen's button in the bottom bar.
 *
 * Throws no exceptions.
 *
 * @param name its name.
 * @return the matcher.
 */
fun tab(name: String): SemanticsMatcher = hasText(name) and isSelectable()

/**
 * Goes from Home to the expense list with the bottom bar.
 *
 * @throws AssertionError if the bar is not there.
 */
fun ComposeTestRule.openExpenses() {
    onNode(tab("Expenses")).performClick()
}
