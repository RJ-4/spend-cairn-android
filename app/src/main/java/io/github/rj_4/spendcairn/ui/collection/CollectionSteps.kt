package io.github.rj_4.spendcairn.ui.collection

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.flow.StateFlow

/** Key of which collection is open, in the saved state. */
private const val OPEN_KEY = "collectionOpen"

/** Key of the step inside the open collection, in the saved state. */
private const val STEP_KEY = "collectionStep"

/** Key of the ID of a collection that was created on these screens, in the saved state. */
private const val CREATED_KEY = "collectionCreated"

/** Key of the ID that a new collection is sent with, in the saved state. */
internal const val NEW_ID_KEY = "collectionNewId"

/** Key of the typed name of a new or renamed collection, in the saved state. */
internal const val NAME_KEY = "collectionName"

/** What is shown of the open collection. */
enum class CollectionStep {
    /** The collection, or the name of a new one. */
    VIEW,

    /** Its name, to change it, and its deletion. */
    EDIT,

    /** The expense list, to choose its expenses. */
    CHOOSE,
}

/**
 * Which collection is open over the main screens, and which of its screens. Both are kept in
 * [drafts], so that they are there again after Android ended the process, and logout forgets them.
 *
 * @property drafts saved state that logout empties.
 */
class CollectionSteps(private val drafts: SavedStateHandle) {
    /** The ID of the open collection, an empty text for a new one, or `null` when none is open. */
    val open: StateFlow<String?> = drafts.getStateFlow(OPEN_KEY, null)

    /** The step inside it. */
    val step: StateFlow<CollectionStep> = drafts.getStateFlow(STEP_KEY, CollectionStep.VIEW)

    /** The ID of the new collection once it is created, or `null`. */
    val created: StateFlow<String?> = drafts.getStateFlow(CREATED_KEY, null)

    /**
     * Opens a collection.
     *
     * Throws no exceptions.
     *
     * @param id its ID.
     */
    fun show(id: String) {
        close()
        drafts[OPEN_KEY] = id
    }

    /** Opens the screens for a new collection. Throws no exceptions. */
    fun showNew() = show("")

    /**
     * Goes to a step of the open collection. A typed name does not come along.
     *
     * Throws no exceptions.
     *
     * @param step the step.
     */
    fun go(step: CollectionStep) {
        drafts.remove<String>(NAME_KEY)
        drafts[STEP_KEY] = step
    }

    /**
     * Keeps the ID of the collection that was just created, and goes on to choose its expenses.
     *
     * Throws no exceptions.
     *
     * @param id its ID.
     */
    fun created(id: String) {
        drafts[CREATED_KEY] = id
        drafts.remove<String>(NEW_ID_KEY)
        go(CollectionStep.CHOOSE)
    }

    /** Closes the collection, and forgets what was typed for it. Throws no exceptions. */
    fun close() {
        drafts[OPEN_KEY] = null
        drafts[CREATED_KEY] = null
        drafts[STEP_KEY] = CollectionStep.VIEW
        drafts.remove<String>(NEW_ID_KEY)
        drafts.remove<String>(NAME_KEY)
    }
}
