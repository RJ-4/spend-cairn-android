package io.github.rj_4.spendcairn.ui.expenseform

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.CollectionDetails
import io.github.rj_4.spendcairn.data.CollectionRef
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.CollectionRow
import io.github.rj_4.spendcairn.data.MAX_COLLECTION_NAME
import io.github.rj_4.spendcairn.data.createOrRename
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Key of the new collection's name in the saved state. */
private const val KEPT_NAME = "newCollection"

/** Why a new collection was not created. */
sealed interface NameProblem {
    /** The name is longer than 50 characters (COL-1). */
    data object TooLong : NameProblem

    /**
     * Another collection has this name (COL-1).
     *
     * @property name the name that was refused.
     */
    data class Used(val name: String) : NameProblem

    /** The user has as many collections as one may have. */
    data object Limit : NameProblem

    /**
     * What the server said about the name.
     *
     * @property message its short message, shown as it is.
     */
    data class Server(val message: String) : NameProblem

    /** The request did not reach the server, or its answer was lost. */
    data object NoConnection : NameProblem

    /** Anything else. */
    data object Other : NameProblem
}

/**
 * The name of a new collection, as it is being typed. It is kept in the saved state.
 *
 * @property text what was typed.
 * @property id ID that the collection gets. It stays while the field is open, whatever the name,
 *   so that a retry after a lost answer creates one collection.
 */
@Serializable
data class NewName(val text: String = "", val id: String)

/**
 * What the panel "Which collections?" shows.
 *
 * @property open whether the panel is shown.
 * @property collections the user's collections, or `null` before they arrived.
 * @property loadFailure why they did not arrive, or `null`.
 * @property new the name that is typed for a new collection, or `null` if none is.
 * @property creating whether the new collection is being sent.
 * @property problem why it was not created, or `null`.
 */
data class CollectionPickerState(
    val open: Boolean = false,
    val collections: List<CollectionRow>? = null,
    val loadFailure: ApiFailure? = null,
    val new: NewName? = null,
    val creating: Boolean = false,
    val problem: NameProblem? = null,
)

/**
 * The panel of the expense form that ticks collections and creates one (COL-12). The ticks are
 * part of the draft, so this class only holds what the panel itself needs. A new name that was
 * being typed is kept in the saved state (APP-3).
 *
 * @property collections where the collections are read and created.
 * @property saved saved state that outlives the process. It must be emptied at logout.
 * @property scope runs the calls. It is the scope of the form's ViewModel.
 * @property chosen ticks a collection that was just created.
 * @throws kotlinx.serialization.SerializationException if the saved text is not a name.
 */
class CollectionPicker(
    private val collections: CollectionRepository,
    private val saved: SavedStateHandle,
    private val scope: CoroutineScope,
    private val chosen: (CollectionRef) -> Unit,
) {
    /** What the panel shows. It is Compose state, as the text field needs. */
    var state by mutableStateOf(
        CollectionPickerState(
            new = saved.get<String>(KEPT_NAME)?.let { Json.decodeFromString<NewName>(it) },
        ),
    )
        private set

    /**
     * Shows the panel and reads the collections, which may have changed since the last time.
     *
     * Throws no exceptions.
     */
    fun open() {
        state = state.copy(open = true)
        retry()
    }

    /**
     * Reads the collections again, for "Retry".
     *
     * Throws no exceptions.
     */
    fun retry() {
        scope.launch { load() }
    }

    /**
     * Closes the panel. A name that was typed stays for the next time.
     *
     * Throws no exceptions.
     */
    fun close() {
        state = state.copy(open = false)
    }

    /**
     * Shows the field for the name of a new collection.
     *
     * Throws no exceptions.
     */
    fun startNew() {
        if (state.new == null) keep(NewName(id = UUID.randomUUID().toString()))
    }

    /**
     * Hides the field for a new name and forgets what was typed, unless it is being sent.
     *
     * Throws no exceptions.
     */
    fun cancelNew() {
        if (state.creating) return
        saved.remove<String>(KEPT_NAME)
        state = state.copy(new = null, problem = null)
    }

    /**
     * Takes over what is typed as the name. What was said about the old one goes.
     *
     * Throws no exceptions.
     *
     * @param text the typed text.
     */
    fun type(text: String) {
        val new = state.new ?: return
        if (state.creating) return
        state = state.copy(problem = null)
        keep(new.copy(text = text))
    }

    /**
     * Creates the collection and ticks it. While one try runs, further taps do nothing. An empty
     * name is not sent, and neither is one that is too long (COL-1).
     *
     * Throws no exceptions.
     */
    fun create() {
        val new = state.new ?: return
        if (state.creating) return
        val name = new.text.trim()
        if (name.isEmpty()) return
        if (name.codePointCount(0, name.length) > MAX_COLLECTION_NAME) {
            state = state.copy(problem = NameProblem.TooLong)
            return
        }
        state = state.copy(creating = true, problem = null)
        scope.launch { finish(collections.createOrRename(new.id, name), name) }
    }

    /**
     * Reads the collections.
     *
     * @return them, or `null` if they did not arrive.
     * @throws kotlin.coroutines.cancellation.CancellationException if the user is no longer in.
     */
    suspend fun load(): List<CollectionRow>? {
        state = state.copy(loadFailure = null)
        return when (val answer = collections.list()) {
            is ApiResult.Success -> answer.value.sections.flatMap { it.collections }
                .also { state = state.copy(collections = it) }
            is ApiResult.Failure -> {
                state = state.copy(loadFailure = answer.failure)
                null
            }
        }
    }

    /**
     * Forgets a typed name, for a form that closes.
     *
     * Throws no exceptions.
     */
    fun forget() {
        saved.remove<String>(KEPT_NAME)
        state = CollectionPickerState()
    }

    /**
     * Shows what came of creating the collection.
     *
     * Throws no exceptions.
     *
     * @param result what came of it.
     * @param name the name that was sent.
     */
    private fun finish(result: ApiResult<CollectionDetails>, name: String) {
        when (result) {
            is ApiResult.Success -> {
                val made = result.value
                saved.remove<String>(KEPT_NAME)
                state = state.copy(
                    new = null,
                    creating = false,
                    collections = state.collections?.let { all ->
                        listOf(made.toRow()) + all.filter { it.id != made.id }
                    },
                )
                chosen(CollectionRef(made.id, made.name))
            }
            is ApiResult.Failure -> {
                // The ID is not this user's: the next try needs another.
                if (result.failure == ApiFailure.NotFound) {
                    state.new?.let { keep(it.copy(id = UUID.randomUUID().toString())) }
                }
                state = state.copy(
                    creating = false,
                    problem = when (val failure = result.failure) {
                        ApiFailure.CollectionNameUsed -> NameProblem.Used(name)
                        ApiFailure.CollectionLimit -> NameProblem.Limit
                        is ApiFailure.InvalidCollection ->
                            failure.errors["name"]?.let { NameProblem.Server(it) }
                                ?: NameProblem.Other
                        ApiFailure.NoConnection -> NameProblem.NoConnection
                        else -> NameProblem.Other
                    },
                )
            }
        }
    }

    /**
     * Holds the name and writes it to the saved state.
     *
     * @param new the name.
     * @throws kotlinx.serialization.SerializationException never: a name can always be written.
     */
    private fun keep(new: NewName) {
        state = state.copy(new = new)
        saved[KEPT_NAME] = Json.encodeToString(new)
    }

    /**
     * The collection as a row of the panel.
     *
     * Throws no exceptions.
     *
     * @return the row.
     */
    private fun CollectionDetails.toRow() = CollectionRow(
        id = id,
        name = name,
        expenseCount = expenseCount,
        firstDate = firstDate,
        lastDate = lastDate,
        myExpenseAmount = totals.myExpenseAmount,
        periodMyExpenseAmount = null,
    )
}
