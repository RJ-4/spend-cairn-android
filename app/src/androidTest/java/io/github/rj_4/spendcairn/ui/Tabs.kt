package io.github.rj_4.spendcairn.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import io.github.rj_4.spendcairn.ui.expense.EXPENSES_TABS_TAG

/** The title of the expense list, and not the tab of the bottom bar with the same word. */
val listTitle: SemanticsMatcher =
    hasText("Expenses") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

/**
 * A screen's button in the bottom bar, and not a tab of the Expenses page with the same word.
 *
 * Throws no exceptions.
 *
 * @param name its name.
 * @return the matcher.
 */
fun tab(name: String): SemanticsMatcher =
    hasText(name) and isSelectable() and !hasAnyAncestor(hasTestTag(EXPENSES_TABS_TAG))

/**
 * Goes from Home to the expense list with the bottom bar.
 *
 * @throws AssertionError if the bar is not there.
 */
fun ComposeTestRule.openExpenses() {
    onNode(tab("Expenses")).performClick()
}
