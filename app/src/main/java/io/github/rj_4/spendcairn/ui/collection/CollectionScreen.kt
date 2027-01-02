package io.github.rj_4.spendcairn.ui.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.expense.LoadFailed
import io.github.rj_4.spendcairn.ui.expense.Message
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.expense.Spinner
import io.github.rj_4.spendcairn.ui.home.CategoryPile
import io.github.rj_4.spendcairn.ui.home.HomeView
import io.github.rj_4.spendcairn.ui.home.Totals
import io.github.rj_4.spendcairn.ui.list.ExpenseRow
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.list.More
import io.github.rj_4.spendcairn.ui.list.days
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The screen of one collection (COL-10): its three totals, a stone for each category, and its
 * expenses by day. A row names the other collections that it is in.
 *
 * Throws no exceptions.
 *
 * @param state the collection and what the server answered.
 * @param id ID of the collection, which "Also in" leaves out.
 * @param position where the screen is scrolled to.
 * @param onBack called when the user taps the arrow.
 * @param onEdit called when the user taps the pencil.
 * @param onRetry called to ask for everything again.
 * @param onLoadMore called when the end of the loaded expenses comes into view.
 * @param onRetryMore called to ask for a next page again.
 * @param onOpen called with the ID of the expense that the user taps.
 * @param onAdd called when the user taps "Add more", or "Add expenses" of an empty collection.
 * @param modifier changes the size or place of the screen.
 */
@Composable
internal fun CollectionScreen(
    state: CollectionState,
    id: String,
    position: LazyListState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryMore: () -> Unit,
    onOpen: (id: String) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TaxiTheme.colors
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    val content = state.content
    Column(
        modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val loaded = content as? CollectionContent.Loaded
        ScreenHeader(loaded?.details?.name.orEmpty(), onBack, back = true) {
            if (loaded != null) {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = stringResource(R.string.collection_edit_action),
                        tint = colors.ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        LazyColumn(state = position, modifier = Modifier.fillMaxSize()) {
            when (content) {
                // A screen that is gone closes, and shows nothing meanwhile.
                CollectionContent.Gone -> Unit
                CollectionContent.Loading -> item(key = "loading") {
                    Spinner(Modifier.fillParentMaxWidth().padding(top = 96.dp))
                }
                is CollectionContent.Failed -> item(key = "failed") {
                    LoadFailed(content.failure, onRetry)
                }
                is CollectionContent.Loaded -> {
                    val details = content.details
                    item(key = "totals") {
                        Column {
                            Totals(details.totals, HomeView.MY_EXPENSES)
                            CategoryPile(details.categories, onCategory = null)
                        }
                    }
                    if (details.expenseCount == 0) {
                        item(key = "empty") {
                            Message(
                                title = stringResource(R.string.collection_none_title),
                                text = stringResource(R.string.collection_none_text),
                                button = stringResource(R.string.collection_add_expenses),
                                onClick = onAdd,
                            )
                        }
                    } else {
                        item(key = "count") { Count(details.expenseCount, onAdd) }
                        days(content.list, state.today, largeText, onOpen) { expense ->
                            ExpenseRow(
                                expense,
                                largeText,
                                onOpen,
                                alsoIn = expense.collections
                                    .filter { it.id != id }
                                    .joinToString { it.name }
                                    .ifEmpty { null },
                            )
                        }
                        if (content.list.latest.nextCursor != null) {
                            item(key = "more") { More(content.list, onLoadMore, onRetryMore) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * How many expenses the collection has, as a heading above them, and "Add more".
 *
 * Throws no exceptions.
 *
 * @param count the server's count.
 * @param onAdd called when the user taps "Add more".
 */
@Composable
private fun Count(count: Int, onAdd: () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 6.dp),
    ) {
        Text(
            text = pluralStringResource(R.plurals.collection_expenses, count, count),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp),
            color = TaxiTheme.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        TextButton(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(
                text = stringResource(R.string.collection_add_more),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline,
                ),
                color = TaxiTheme.colors.ink,
            )
        }
    }
}
