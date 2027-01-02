package io.github.rj_4.spendcairn.ui.collection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner

/**
 * Which collection is open over the main screens, with the place of its ViewModels.
 *
 * @property steps opens and closes collections.
 * @property open the ID of the open one, an empty text for a new one, or `null`.
 * @property owner where its ViewModels live, or `null` when none is open.
 */
internal class CollectionHost(
    val steps: CollectionSteps,
    val open: String?,
    val owner: ViewModelStoreOwner?,
)

/**
 * The host of the collections. Call it above what leaves the screen while a collection is open,
 * such as the expense form, so that the collection keeps its ViewModels meanwhile.
 *
 * Throws no exceptions.
 *
 * @param drafts saved state that logout empties.
 * @return the host.
 */
@Composable
internal fun rememberCollectionHost(drafts: SavedStateHandle): CollectionHost {
    val steps = remember(drafts) { CollectionSteps(drafts) }
    val open by steps.open.collectAsStateWithLifecycle()
    // Each opening of a collection gets new ViewModels, which are gone when it closes.
    val owner = if (open != null) rememberViewModelStoreOwner() else null
    return CollectionHost(steps, open, owner)
}

/**
 * Shows the main screens, or a collection on top of them. The main screens keep their saved state,
 * such as the scroll position.
 *
 * Throws no exceptions.
 *
 * @param host which collection is open.
 * @param collection the screens of a collection. Its `id` is `null` for a new one.
 * @param main the screens underneath. It calls `onOpenCollection` with the ID of a collection and
 *   `onNewCollection` for a new one.
 */
@Composable
internal fun CollectionOver(
    host: CollectionHost,
    collection: @Composable (id: String?, onClose: () -> Unit) -> Unit,
    main: @Composable (onOpenCollection: (String) -> Unit, onNewCollection: () -> Unit) -> Unit,
) {
    val kept = rememberSaveableStateHolder()
    val owner = host.owner
    if (owner != null) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            collection(host.open?.ifEmpty { null }, host.steps::close)
        }
    } else {
        kept.SaveableStateProvider("main") { main(host.steps::show, host.steps::showNew) }
    }
}
