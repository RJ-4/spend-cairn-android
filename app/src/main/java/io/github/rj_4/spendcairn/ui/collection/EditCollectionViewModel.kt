package io.github.rj_4.spendcairn.ui.collection

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.CollectionDetails
import io.github.rj_4.spendcairn.data.CollectionRepository
import kotlinx.coroutines.launch

/**
 * The question before a collection is deleted.
 *
 * @property deleting whether the delete is running.
 * @property failure why the last one did not work, or `null`.
 */
data class DeleteQuestion(val deleting: Boolean = false, val failure: ApiFailure? = null)

/** What the screen that edits a collection shows. */
sealed interface EditCollectionState {
    /** Waiting for the collection. */
    data object Loading : EditCollectionState

    /**
     * The collection did not arrive.
     *
     * @property failure why it did not.
     */
    data class NotLoaded(val failure: ApiFailure) : EditCollectionState

    /**
     * The name of the collection, to change.
     *
     * @property original the collection as it was opened.
     * @property name the text of the field.
     * @property saving whether the new name is being sent.
     * @property problem why the last save did not work, or `null`.
     * @property question the question before a delete, or `null` when it is not asked.
     */
    data class Open(
        val original: CollectionDetails,
        val name: String,
        val saving: Boolean = false,
        val problem: NameProblem? = null,
        val question: DeleteQuestion? = null,
    ) : EditCollectionState {
        /** Whether "Save changes" does anything. A name that was used must be changed first. */
        val canSave: Boolean
            get() = name.isNotBlank() && !saving && problem !is NameProblem.Used
    }

    /** The name is saved, and the collection is shown again. */
    data object Saved : EditCollectionState

    /** The collection is deleted, here or elsewhere, and there is nothing left to show. */
    data object Gone : EditCollectionState
}

/**
 * Renames and deletes a collection (COL-3). The last rename wins.
 *
 * @property id ID of the collection.
 * @property collections where it is stored.
 * @property drafts saved state that keeps the typed name when Android ends the process.
 */
class EditCollectionViewModel(
    private val id: String,
    private val collections: CollectionRepository,
    private val drafts: SavedStateHandle,
) : ViewModel() {
    /** What the screen shows. */
    var state: EditCollectionState by mutableStateOf(EditCollectionState.Loading)
        private set

    /** Whether a rename may have been stored although no answer said so. */
    private var renameUnknown = false

    init {
        load()
    }

    /**
     * Asks for the collection, also for the Retry button.
     *
     * Throws no exceptions.
     */
    fun load() {
        state = EditCollectionState.Loading
        viewModelScope.launch {
            state = when (val answer = collections.collection(id)) {
                is ApiResult.Success -> EditCollectionState.Open(
                    answer.value,
                    drafts[NAME_KEY] ?: answer.value.name,
                )
                is ApiResult.Failure -> if (answer.failure == ApiFailure.NotFound) {
                    EditCollectionState.Gone
                } else {
                    EditCollectionState.NotLoaded(answer.failure)
                }
            }
        }
    }

    /**
     * Keeps what is typed. Nothing changes while the name is being sent.
     *
     * Throws no exceptions.
     *
     * @param text the text of the field.
     */
    fun type(text: String) {
        val open = open() ?: return
        if (open.saving) return
        val name = limitName(text)
        drafts[NAME_KEY] = name
        state = open.copy(name = name, problem = open.problem.takeIf { name == open.name })
    }

    /**
     * Sends the new name. A name that did not change closes the screen without a call, unless an
     * earlier rename may have been stored: then the old name has to be sent again.
     *
     * Throws no exceptions.
     */
    fun save() {
        val open = open() ?: return
        if (!open.canSave) return
        val name = open.name.trim()
        if (name == open.original.name && !renameUnknown) {
            state = EditCollectionState.Saved
            return
        }
        state = open.copy(saving = true, problem = null)
        viewModelScope.launch {
            state = when (val answer = collections.rename(id, name)) {
                is ApiResult.Success -> EditCollectionState.Saved
                is ApiResult.Failure -> if (answer.failure == ApiFailure.NotFound) {
                    EditCollectionState.Gone
                } else {
                    // Without an answer, or with an error of the server, it may be stored.
                    if (answer.failure == ApiFailure.NoConnection || answer.failure is ApiFailure.Other) {
                        renameUnknown = true
                    }
                    open.copy(saving = false, problem = answer.failure.nameProblem(name))
                }
            }
        }
    }

    /** Asks before a delete. Throws no exceptions. */
    fun askToDelete() {
        val open = open() ?: return
        if (!open.saving) state = open.copy(question = DeleteQuestion())
    }

    /** Closes the question, unless the delete is running. Throws no exceptions. */
    fun keep() {
        val open = open() ?: return
        if (open.question?.deleting != true) state = open.copy(question = null)
    }

    /**
     * Deletes the collection after the user confirmed. Its expenses stay. One that is gone already
     * counts as deleted.
     *
     * Throws no exceptions.
     */
    fun delete() {
        val open = open() ?: return
        if (open.question == null || open.question.deleting) return
        state = open.copy(question = DeleteQuestion(deleting = true))
        viewModelScope.launch {
            val failure = (collections.delete(id) as? ApiResult.Failure)?.failure
            state = if (failure == null || failure == ApiFailure.NotFound) {
                EditCollectionState.Gone
            } else {
                open.copy(question = DeleteQuestion(failure = failure))
            }
        }
    }

    /**
     * The state with the field, or `null` when there is none.
     *
     * Throws no exceptions.
     *
     * @return the open state.
     */
    private fun open() = state as? EditCollectionState.Open
}
