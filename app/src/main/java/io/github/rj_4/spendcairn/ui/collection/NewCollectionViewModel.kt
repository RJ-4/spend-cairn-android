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
import java.util.UUID
import kotlinx.coroutines.launch

/**
 * What the screen of a new collection shows.
 *
 * @property name the text of the field.
 * @property saving whether it is being sent.
 * @property problem why the last try did not work, or `null`.
 * @property created the ID of the collection once it is stored, or `null`.
 */
data class NewCollectionState(
    val name: String = "",
    val saving: Boolean = false,
    val problem: NameProblem? = null,
    val created: String? = null,
) {
    /** Whether the button does anything. A name that was used must be changed first. */
    val canSave: Boolean
        get() = name.isNotBlank() && !saving && problem !is NameProblem.Used
}

/**
 * Creates a collection (COL-1). The ID is made once and kept with the typed name, so that a second
 * try after a lost answer creates nothing twice.
 *
 * @property collections where the collection is stored.
 * @property drafts saved state that keeps the name and the ID when Android ends the process.
 * @property newId makes the ID of a collection. Tests replace it.
 */
class NewCollectionViewModel(
    private val collections: CollectionRepository,
    private val drafts: SavedStateHandle,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    /** What the screen shows. */
    var state by mutableStateOf(NewCollectionState(drafts[NAME_KEY] ?: ""))
        private set

    /**
     * Keeps what is typed. Nothing changes while the name is being sent.
     *
     * Throws no exceptions.
     *
     * @param text the text of the field.
     */
    fun type(text: String) {
        if (state.saving) return
        val name = limitName(text)
        drafts[NAME_KEY] = name
        state = state.copy(
            name = name,
            problem = state.problem.takeIf { name == state.name },
        )
    }

    /**
     * Creates the collection. Nothing happens for a blank or used name, or while one is sent.
     *
     * Throws no exceptions.
     */
    fun save() {
        if (!state.canSave) return
        val name = state.name.trim()
        val id = drafts.get<String>(NEW_ID_KEY) ?: newId().also { drafts[NEW_ID_KEY] = it }
        state = state.copy(saving = true, problem = null)
        viewModelScope.launch {
            state = when (val answer = send(id, name)) {
                is ApiResult.Success -> state.copy(saving = false, created = answer.value.id)
                is ApiResult.Failure ->
                    state.copy(saving = false, problem = answer.failure.nameProblem(name))
            }
        }
    }

    /**
     * Sends the new collection. The ID can be taken although this screen made it: an earlier try
     * was stored, its answer was lost, and the name was changed since. Then that collection gets
     * the new name.
     *
     * @param id its ID.
     * @param name its name.
     * @return the collection, or why there is none.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    private suspend fun send(id: String, name: String): ApiResult<CollectionDetails> {
        val answer = collections.create(id, name)
        if ((answer as? ApiResult.Failure)?.failure != ApiFailure.CollectionIdConflict) return answer
        val renamed = collections.rename(id, name)
        if ((renamed as? ApiResult.Failure)?.failure == ApiFailure.NotFound) {
            // The ID is not this user's: the next try makes another.
            drafts.remove<String>(NEW_ID_KEY)
        }
        return renamed
    }
}
