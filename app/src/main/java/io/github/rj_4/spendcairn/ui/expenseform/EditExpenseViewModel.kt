package io.github.rj_4.spendcairn.ui.expenseform

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseEdit
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.NewExpense
import io.github.rj_4.spendcairn.data.editTo
import io.github.rj_4.spendcairn.data.todayInIndia
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Key of the changed form in the saved state. */
private const val KEPT_EDIT = "expenseEdit"

/**
 * A changed form, as it is kept for when Android ends the app's process.
 *
 * @property original the expense as it was opened, whose version the edit starts from.
 * @property draft what the form holds.
 * @property sent the saves that may have reached the server, as in [EditState.Open.sent].
 */
@Serializable
private data class KeptEdit(
    val original: Expense,
    val draft: ExpenseDraft,
    val sent: List<NewExpense>,
)

/** What the screen of a stored expense shows. */
sealed interface EditState {
    /** Waiting for the expense. */
    data object Loading : EditState

    /**
     * The expense did not arrive.
     *
     * @property failure why it did not.
     */
    data class NotLoaded(val failure: ApiFailure) : EditState

    /**
     * The form with the expense.
     *
     * @property original the stored expense that the next save starts from: the one that was opened,
     *   or the user's own earlier save that was found stored.
     * @property form what the form holds and says.
     * @property dialog what is asked or said over the form, or `null`.
     * @property sent what the form held at each save from [original] that may have reached the
     *   server, the oldest first. Any one of them can be the stored one.
     * @property filledFrom version of the expense that the form was filled from. It changes only
     *   when the latest version is shown, which the screen then starts at the top.
     */
    data class Open(
        val original: Expense,
        val form: ExpenseFormState,
        val dialog: EditDialog? = null,
        val sent: List<NewExpense> = emptyList(),
        val filledFrom: Int = original.version,
    ) : EditState {
        /** Whether a save or a delete is running, during which nothing else can be done. */
        val busy: Boolean
            get() = form.saving || (dialog as? EditDialog.ConfirmDelete)?.deleting == true
    }

    /** The expense is saved, deleted or already gone, so that the screen closes. */
    data object Done : EditState
}

/** What is asked or said over the form of a stored expense. */
sealed interface EditDialog {
    /**
     * The question before the expense is deleted (EXP-8).
     *
     * @property deleting whether the delete is running.
     * @property failure why the last try did not work, or `null`.
     */
    data class ConfirmDelete(
        val deleting: Boolean = false,
        val failure: ApiFailure? = null,
    ) : EditDialog

    /**
     * The save was refused, because the expense was changed elsewhere (EXP-7).
     *
     * @property latest the expense as it is stored now.
     */
    data class ChangedElsewhere(val latest: Expense) : EditDialog

    /** The changes cannot be saved, because the expense was deleted elsewhere. */
    data object DeletedElsewhere : EditDialog
}

/**
 * Holds the form of a stored expense, and saves or deletes it. It reads the expense when it is
 * made, so that the form starts from the newest version.
 *
 * A changed form is also written to the saved state, so that it is there again if Android ends the
 * app's process (APP-3).
 *
 * @property id ID of the expense.
 * @property expenses where the expense is stored.
 * @param collections the user's collections, for the panel that ticks them.
 * @property saved saved state that outlives the process. It must be emptied at logout.
 * @property clock gives the current moment. Tests replace it.
 * @throws kotlinx.serialization.SerializationException if the saved text is not a changed form.
 */
class EditExpenseViewModel(
    private val id: String,
    private val expenses: ExpenseRepository,
    collections: CollectionRepository,
    private val saved: SavedStateHandle,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {
    /** What the screen shows. It is Compose state for the same reason as in the add form. */
    var state: EditState by mutableStateOf(restored() ?: EditState.Loading)
        private set

    /** The panel that ticks collections (COL-12). */
    val picker = CollectionPicker(collections, saved, viewModelScope) { made ->
        change { it.with(made) }
    }

    init {
        if (state == EditState.Loading) load()
    }

    /**
     * Reads the expense, at the start and for "Retry". One that is gone closes the screen: that is
     * no error, and the list loads again without it.
     *
     * Throws no exceptions.
     */
    fun load() {
        state = EditState.Loading
        viewModelScope.launch {
            state = when (val answer = expenses.expense(id)) {
                is ApiResult.Success -> opened(answer.value)
                is ApiResult.Failure ->
                    if (answer.failure == ApiFailure.NotFound) EditState.Done
                    else EditState.NotLoaded(answer.failure)
            }
        }
    }

    /**
     * Takes over what the user typed or chose. A new bill amount does not change the amount paid,
     * so the amounts are opened as soon as they differ, and the user sees it.
     *
     * Throws no exceptions.
     *
     * @param edit turns the draft into the new one.
     */
    fun change(edit: (ExpenseDraft) -> ExpenseDraft) {
        val open = idle() ?: return
        val form = open.form.changed(edit, todayInIndia(clock))
        val draft = form.draft
        state = open.copy(
            form = form.copy(draft = draft.copy(expanded = draft.expanded || draft.amountsDiffer)),
        )
        keep()
    }

    /**
     * Chooses the day before today in India, as it is at this moment (EXP-1).
     *
     * Throws no exceptions.
     */
    fun chooseYesterday() = change { it.copy(date = todayInIndia(clock).minusDays(1)) }

    /**
     * Reads the date in India again, for a form that was left open past midnight.
     *
     * Throws no exceptions.
     */
    fun refreshToday() {
        val open = state as? EditState.Open ?: return
        state = open.copy(form = open.form.copy(today = todayInIndia(clock)))
    }

    /**
     * Saves the changed fields, for "Save changes" and "Retry" (EXP-6). Invalid values are shown
     * and nothing is sent (EXP-5). An unchanged expense is not sent, unless an earlier save may
     * have been stored: then the user set something back, and the server says that the version has
     * moved on. Nothing happens while a new collection is being created, which the expense would
     * be saved without (COL-12).
     *
     * Throws no exceptions.
     */
    fun save() {
        val open = idle() ?: return
        if (picker.state.creating) return
        val today = todayInIndia(clock)
        val form = open.form.tapped(today)
        if (!form.saving) {
            state = open.copy(form = form)
            return
        }
        val values = valuesOf(open.original, form.draft, today)
        val edit = open.original.editTo(values)
        if (open.sent.isEmpty() && edit == ExpenseEdit(open.original.version)) {
            done()
            return
        }
        state = open.copy(form = form, sent = open.sent + values)
        keep()
        viewModelScope.launch { send(edit, values) }
    }

    /**
     * Asks whether to delete the expense (EXP-8). Nothing happens while a new collection is being
     * created: its tick would be dropped while the question is open (COL-12).
     *
     * Throws no exceptions.
     */
    fun askToDelete() {
        val open = idle() ?: return
        if (picker.state.creating) return
        state = open.copy(dialog = EditDialog.ConfirmDelete())
    }

    /**
     * Closes the question without deleting, unless the delete is already running.
     *
     * Throws no exceptions.
     */
    fun keepExpense() {
        val open = state as? EditState.Open ?: return
        if (open.dialog is EditDialog.ConfirmDelete && !open.busy) state = open.copy(dialog = null)
    }

    /**
     * Deletes the expense, after the question, and for "Retry". One that is already gone is what
     * the user asked for.
     *
     * Throws no exceptions.
     */
    fun delete() {
        val open = state as? EditState.Open ?: return
        if (open.dialog !is EditDialog.ConfirmDelete || open.busy) return
        state = open.copy(dialog = EditDialog.ConfirmDelete(deleting = true))
        viewModelScope.launch {
            val failure = (expenses.delete(id) as? ApiResult.Failure)?.failure
            if (failure == null || failure == ApiFailure.NotFound) {
                done()
            } else {
                show(EditDialog.ConfirmDelete(failure = failure))
            }
        }
    }

    /**
     * Fills the form with the expense as it is stored now, after a change elsewhere (EXP-7). The
     * user was told that the own changes are not saved.
     *
     * Throws no exceptions.
     */
    fun showLatest() {
        val dialog = (state as? EditState.Open)?.dialog as? EditDialog.ChangedElsewhere ?: return
        saved.remove<String>(KEPT_EDIT)
        state = opened(dialog.latest)
    }

    /**
     * Forgets the changes, for a screen that the user closes. While a save or a delete runs, the
     * screen stays, so that the user learns what came of it (APP-3).
     *
     * Throws no exceptions.
     *
     * @return whether the screen may close.
     */
    fun discard(): Boolean {
        if ((state as? EditState.Open)?.busy == true) return false
        saved.remove<String>(KEPT_EDIT)
        picker.forget()
        return true
    }

    /**
     * The open form, if the user can act on it: nothing runs and nothing is asked.
     *
     * Throws no exceptions.
     *
     * @return the state, or `null`.
     */
    private fun idle(): EditState.Open? =
        (state as? EditState.Open)?.takeIf { !it.busy && it.dialog == null }

    /**
     * What the form holds, as the values that the expense is to have. The category is among them
     * only if the user changed it: a sent one counts as the user's choice (CAT-1), and one that
     * the server set later is no difference. The collections too are among them only if the ticks
     * changed (COL-12).
     *
     * @param original the expense as it was opened.
     * @param draft what the form holds, without problems.
     * @param today the date in India.
     * @return the values.
     * @throws ClassCastException if an amount is not valid.
     */
    private fun valuesOf(original: Expense, draft: ExpenseDraft, today: LocalDate): NewExpense =
        draft.toExpense(today).copy(
            category = draft.category.takeIf { it != original.category },
            collectionIds = draft.collectionIds.takeIf { !original.hasExactly(it) },
        )

    /**
     * Sends the edit and shows what came of it.
     *
     * @param edit the version and the changed fields.
     * @param values what the form holds.
     * @throws kotlin.coroutines.cancellation.CancellationException if the user is no longer in.
     */
    private suspend fun send(edit: ExpenseEdit, values: NewExpense) {
        when (val answer = expenses.edit(id, edit)) {
            is ApiResult.Success -> done()
            is ApiResult.Failure -> when (answer.failure) {
                ApiFailure.ExpenseChanged -> compare(values)
                ApiFailure.NotFound -> show(EditDialog.DeletedElsewhere)
                else -> notSaved(answer.failure)
            }
        }
    }

    /**
     * Reads the newest version after a refused save, and tells the user's own earlier save, whose
     * answer did not arrive, from a change elsewhere.
     *
     * If the stored expense has every value of the form, nothing is left to save. If the one edit
     * since [EditState.Open.original] has the values of an earlier save, the form's later changes
     * are saved on top of it (APP-3). Otherwise the user is told that it was changed elsewhere.
     *
     * A category or collections that the user set back after sending others are compared too, or
     * the sent ones would stay stored without a word.
     *
     * @param values what the form holds, as the refused save sent it.
     * @throws kotlin.coroutines.cancellation.CancellationException if the user is no longer in.
     */
    private suspend fun compare(values: NewExpense) {
        // The version has moved on, so the refused save is not the stored one. An earlier one may be.
        val refused = state as? EditState.Open ?: return
        state = refused.copy(sent = refused.sent.dropLast(1))
        when (val answer = expenses.expense(id)) {
            is ApiResult.Success -> {
                val latest = answer.value
                val open = state as? EditState.Open ?: return
                var all = values
                if (open.sent.any { it.category != null }) {
                    all = all.copy(category = open.form.draft.category)
                }
                if (open.sent.any { it.collectionIds != null }) {
                    all = all.copy(collectionIds = open.form.draft.collectionIds)
                }
                // Each edit raises the version by 1, so a higher one holds a change that is not
                // this form's.
                val own = latest.version == open.original.version + 1 &&
                    open.sent.any { latest.has(it) }
                when {
                    latest.has(all) -> done()
                    own -> saveOnTopOf(latest, values)
                    else -> show(EditDialog.ChangedElsewhere(latest))
                }
            }
            is ApiResult.Failure ->
                if (answer.failure == ApiFailure.NotFound) show(EditDialog.DeletedElsewhere)
                else notSaved(answer.failure)
        }
    }

    /**
     * Saves what the form holds over the user's own earlier save, which becomes the expense that
     * the form starts from.
     *
     * A category that the user never chose stays as it is stored, because the server may have set
     * it since (CAT-1). Collections that the user never changed stay as stored too.
     *
     * @param latest the stored expense, which is that earlier save.
     * @param values what the form holds.
     * @throws kotlin.coroutines.cancellation.CancellationException if the user is no longer in.
     */
    private suspend fun saveOnTopOf(latest: Expense, values: NewExpense) {
        val open = state as? EditState.Open ?: return
        val typed = open.form.draft
        val chosen =
            typed.category != open.original.category || open.sent.any { it.category != null }
        val category = if (chosen) typed.category else latest.category
        val ticked = !open.original.hasExactly(typed.collectionIds) ||
            open.sent.any { it.collectionIds != null }
        val kept = if (ticked) typed.collections else latest.collections
        val draft = typed.copy(category = category, collections = kept)
        val rest = values.copy(
            category = category.takeIf { it != latest.category },
            collectionIds = draft.collectionIds.takeIf { !latest.hasExactly(it) },
        )
        state = open.copy(
            original = latest,
            form = open.form.copy(draft = draft),
            sent = listOf(rest),
        )
        keep()
        send(latest.editTo(rest), rest)
    }

    /**
     * Whether the stored expense has every one of these values.
     *
     * Throws no exceptions.
     *
     * @param values what a form held. A `null` category counts as the same.
     * @return whether an edit to them would change nothing.
     */
    private fun Expense.has(values: NewExpense): Boolean = editTo(values) == ExpenseEdit(version)

    /**
     * Whether the expense is in these collections and in no other.
     *
     * Throws no exceptions.
     *
     * @param ids IDs of collections.
     * @return whether they are its collections, in any order.
     */
    private fun Expense.hasExactly(ids: List<String>): Boolean =
        collections.map { it.id }.toSet() == ids.toSet()

    /**
     * Puts a dialog over the form, which is then not being sent any more.
     *
     * Throws no exceptions.
     *
     * @param dialog what to ask or say.
     */
    private fun show(dialog: EditDialog) {
        val open = state as? EditState.Open ?: return
        state = open.copy(form = open.form.copy(saving = false), dialog = dialog)
    }

    /**
     * Keeps what was typed and says why it is not saved (APP-3).
     *
     * Throws no exceptions.
     *
     * @param failure why the save did not work.
     */
    private fun notSaved(failure: ApiFailure) {
        val open = state as? EditState.Open ?: return
        state = open.copy(form = open.form.failed(failure))
        keep()
        if (Field.COLLECTIONS in open.form.failed(failure).refused) {
            viewModelScope.launch { loadTicks() }
        }
    }

    /**
     * Loads the collections again after one was refused, and drops the ticks of those that are
     * gone.
     *
     * @throws kotlin.coroutines.cancellation.CancellationException if the user is no longer in.
     */
    private suspend fun loadTicks() {
        val now = picker.load() ?: return
        val open = idle() ?: return
        state = open.copy(form = open.form.stillThere(now))
        keep()
    }

    /** Forgets the changes and closes the screen. Throws no exceptions. */
    private fun done() {
        saved.remove<String>(KEPT_EDIT)
        picker.forget()
        state = EditState.Done
    }

    /**
     * The form of an expense as it was just read.
     *
     * @param expense the expense.
     * @return the state.
     * @throws IllegalArgumentException if an amount is below 0.
     * @throws ArithmeticException if an amount has a part smaller than a paisa.
     */
    private fun opened(expense: Expense) = EditState.Open(
        original = expense,
        form = ExpenseFormState(expense.toDraft(), todayInIndia(clock)),
    )

    /**
     * The changed form of this expense from before Android ended the process.
     *
     * @return the form, or `null` if there is none.
     * @throws kotlinx.serialization.SerializationException if the saved text is not a form.
     */
    private fun restored(): EditState.Open? = saved.get<String>(KEPT_EDIT)
        ?.let { Json.decodeFromString<KeptEdit>(it) }
        ?.takeIf { it.original.id == id }
        ?.let {
            EditState.Open(
                original = it.original,
                form = ExpenseFormState(it.draft, todayInIndia(clock)),
                sent = it.sent,
            )
        }

    /**
     * Writes the form to the saved state, if the user changed it. An unchanged one is simply read
     * from the server again.
     *
     * @throws IllegalArgumentException if an amount is below 0.
     * @throws ArithmeticException if an amount has a part smaller than a paisa.
     */
    private fun keep() {
        val open = state as? EditState.Open ?: return
        if (open.sent.isEmpty() && open.form.draft == open.original.toDraft()) {
            saved.remove<String>(KEPT_EDIT)
        } else {
            saved[KEPT_EDIT] =
                Json.encodeToString(KeptEdit(open.original, open.form.draft, open.sent))
        }
    }
}
