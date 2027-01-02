package io.github.rj_4.spendcairn.ui.collection

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.todayInIndia
import java.time.LocalDate

/**
 * Everything about one collection, over the main screens: a new one, which asks for its name, or
 * an existing one (COL-10), with the screens that choose its expenses (COL-11) and that rename
 * and delete it (COL-3). It takes the back button, and forgets what was typed when it closes.
 *
 * Throws no exceptions.
 *
 * @param id ID of the collection, or `null` to create one.
 * @param expenses the user's expenses.
 * @param collections the user's collections.
 * @param drafts saved state that logout empties. It keeps the step and the typed name when Android
 *   ends the process.
 * @param onOpen called with the ID of the expense that the user taps.
 * @param onClose called to go back to the screens underneath.
 * @param modifier changes the size or place of the screen.
 * @param today gives the current date in India. Tests replace it.
 */
@Composable
fun CollectionRoute(
    id: String?,
    expenses: ExpenseRepository,
    collections: CollectionRepository,
    drafts: SavedStateHandle,
    onOpen: (expenseId: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    today: () -> LocalDate = { todayInIndia() },
) {
    val steps = remember(drafts) { CollectionSteps(drafts) }
    val step by steps.step.collectAsStateWithLifecycle()
    val created by steps.created.collectAsStateWithLifecycle()
    val close = {
        steps.close()
        onClose()
    }
    val shown = id ?: created
    if (shown == null) {
        NewCollectionRoute(collections, drafts, steps::created, close, modifier)
        return
    }
    val view = viewModel(key = "collection-$shown") {
        CollectionViewModel(shown, collections, expenses, today)
    }
    when (step) {
        CollectionStep.VIEW -> {
            val state by view.state.collectAsStateWithLifecycle()
            BackHandler(onBack = close)
            // The app can stay in memory for days, and nothing else tells that the day changed.
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { view.checkDate() }
            if (state.content == CollectionContent.Gone) LaunchedEffect(Unit) { close() }
            val position = rememberSaveable(shown, saver = LazyListState.Saver) { LazyListState() }
            CollectionScreen(
                state = state,
                id = shown,
                position = position,
                onBack = close,
                onEdit = { steps.go(CollectionStep.EDIT) },
                onRetry = view::retry,
                onLoadMore = view::loadMore,
                onRetryMore = view::retryMore,
                onOpen = onOpen,
                onAdd = { steps.go(CollectionStep.CHOOSE) },
                modifier = modifier,
            )
        }
        CollectionStep.CHOOSE -> {
            DisposableEffect(view) {
                view.hold(true)
                onDispose { view.hold(false) }
            }
            Fresh {
                ChooseRoute(
                    shown,
                    expenses,
                    collections,
                    onDone = { steps.go(CollectionStep.VIEW) },
                    onGone = close,
                    modifier = modifier,
                    today = today,
                )
            }
        }
        CollectionStep.EDIT -> Fresh {
            EditCollectionRoute(
                shown,
                collections,
                drafts,
                onBack = { steps.go(CollectionStep.VIEW) },
                onGone = close,
                modifier = modifier,
            )
        }
    }
}

/**
 * Gives what it shows new ViewModels, which are gone when it leaves.
 *
 * Throws no exceptions.
 *
 * @param content the screen.
 */
@Composable
private fun Fresh(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalViewModelStoreOwner provides rememberViewModelStoreOwner(),
        content = content,
    )
}

/**
 * The screen of a new collection, connected to its ViewModel.
 *
 * Throws no exceptions.
 *
 * @param collections where the collection is stored.
 * @param drafts saved state that keeps the typed name.
 * @param onCreated called with its ID once it is stored.
 * @param onClose called when the user closes the screen.
 * @param modifier changes the size or place of the screen.
 */
@Composable
private fun NewCollectionRoute(
    collections: CollectionRepository,
    drafts: SavedStateHandle,
    onCreated: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val new = viewModel { NewCollectionViewModel(collections, drafts) }
    val state = new.state
    // Back is taken also while the name is sent, so that the screen cannot close then.
    val close = { if (!new.state.saving) onClose() }
    BackHandler(onBack = close)
    state.created?.let { LaunchedEffect(it) { onCreated(it) } }
    NewCollectionScreen(state, new::type, new::save, close, modifier)
}

/**
 * The screen that renames and deletes a collection, connected to its ViewModel.
 *
 * Throws no exceptions.
 *
 * @param id ID of the collection.
 * @param collections where it is stored.
 * @param drafts saved state that keeps the typed name.
 * @param onBack called to show the collection again.
 * @param onGone called when the collection is deleted, here or elsewhere.
 * @param modifier changes the size or place of the screen.
 */
@Composable
private fun EditCollectionRoute(
    id: String,
    collections: CollectionRepository,
    drafts: SavedStateHandle,
    onBack: () -> Unit,
    onGone: () -> Unit,
    modifier: Modifier,
) {
    val edit = viewModel { EditCollectionViewModel(id, collections, drafts) }
    val state = edit.state
    val back = { if ((edit.state as? EditCollectionState.Open)?.saving != true) onBack() }
    BackHandler(onBack = back)
    when (state) {
        EditCollectionState.Saved -> LaunchedEffect(Unit) { onBack() }
        EditCollectionState.Gone -> LaunchedEffect(Unit) { onGone() }
        else -> Unit
    }
    EditCollectionScreen(
        state = state,
        onType = edit::type,
        onSave = edit::save,
        onBack = back,
        onRetry = edit::load,
        onDelete = edit::askToDelete,
        onConfirm = edit::delete,
        onKeep = edit::keep,
        modifier = modifier,
    )
}
