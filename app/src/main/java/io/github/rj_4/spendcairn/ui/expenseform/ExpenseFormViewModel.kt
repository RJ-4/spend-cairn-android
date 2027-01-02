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
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.NewExpense
import io.github.rj_4.spendcairn.data.PaymentModeStore
import io.github.rj_4.spendcairn.data.editTo
import io.github.rj_4.spendcairn.data.todayInIndia
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** Key of the draft in the saved state. */
private const val DRAFT = "expenseDraft"

/**
 * Holds the form for a new expense and saves it.
 *
 * One form adds one expense: its ID is made once and used for every try (EXP-10). The draft with
 * that ID is also written to the saved state, so that it is there again if Android ends the app's
 * process (APP-3).
 *
 * The state is Compose state, not a flow, because a text field loses characters when its text comes
 * back late.
 *
 * @property expenses where the expense is stored.
 * @param collections the user's collections, for the panel that ticks them.
 * @property saved saved state that outlives the process. It must be emptied at logout.
 * @property paymentModes remembers the last used payment mode (EXP-2).
 * @property clock gives the current moment. Tests replace it.
 */
class ExpenseFormViewModel(
    private val expenses: ExpenseRepository,
    collections: CollectionRepository,
    private val saved: SavedStateHandle,
    private val paymentModes: PaymentModeStore,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {
    /** What the screen shows. */
    var state by mutableStateOf(ExpenseFormState(restored() ?: newDraft(), todayInIndia(clock)))
        private set

    /** The panel that ticks collections (COL-12). */
    val picker = CollectionPicker(collections, saved, viewModelScope) { made ->
        change { it.with(made) }
    }

    init {
        keep()
    }

    /**
     * Takes over what the user typed or chose. A message of the server about a field goes when the
     * field changes. Nothing happens while the expense is being sent, or once it is stored: a late
     * tap must not bring back the draft with its used ID.
     *
     * Throws no exceptions.
     *
     * @param edit turns the draft into the new one.
     */
    fun change(edit: (ExpenseDraft) -> ExpenseDraft) {
        if (state.saving || state.saved) return
        state = state.changed(edit, todayInIndia(clock))
        keep()
    }

    /**
     * Chooses the day before today in India, as it is at this moment (EXP-1). The form can have
     * been open past midnight, so the day that the screen last showed is not used.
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
        state = state.copy(today = todayInIndia(clock))
    }

    /**
     * Saves the expense, for "Save" and "Retry". While one try runs, further taps do nothing
     * (EXP-10). Invalid values are shown and nothing is sent (EXP-5). Nothing happens while a new
     * collection is being created, which the expense would be saved without (COL-12).
     *
     * Throws no exceptions.
     */
    fun save() {
        if (state.saving || state.saved || picker.state.creating) return
        val today = todayInIndia(clock)
        state = state.tapped(today)
        if (!state.saving) return
        if (state.draft.collections.isNotEmpty()) {
            state = state.copy(draft = state.draft.copy(collectionsSent = true))
        }
        keep()
        var expense = state.draft.toExpense(today)
        // Also an empty list, after an earlier try that may be stored with some.
        if (state.draft.collectionsSent) {
            expense = expense.copy(collectionIds = state.draft.collectionIds)
        }
        viewModelScope.launch { finish(send(expense)) }
    }

    /**
     * Forgets the draft, for a form that the user closes. While the expense is being sent, the
     * form stays: a correction after a lost answer takes several calls (decision 0013), and
     * closing would stop them, so that the old values stay stored without a word. It would also
     * hide that a save failed (APP-3). The outcome arrives within the time limits of the calls.
     *
     * Throws no exceptions.
     *
     * @return whether the form may close.
     */
    fun discard(): Boolean {
        if (state.saving) return false
        saved.remove<String>(DRAFT)
        picker.forget()
        return true
    }

    /**
     * Adds the expense. If the ID is already stored with other values, an earlier try did reach
     * the server and only its answer was lost. What the user changed since is then saved as an
     * edit, so that the stored expense has the values on the screen (decision 0013).
     *
     * @param expense what the form holds.
     * @return the stored expense, or why it is not stored as sent.
     * @throws kotlin.coroutines.cancellation.CancellationException if the user is no longer in.
     */
    private suspend fun send(expense: NewExpense): ApiResult<Expense> {
        val added = expenses.add(expense)
        if (added != ApiResult.Failure(ApiFailure.ExpenseIdConflict)) return added
        return when (val stored = expenses.expense(expense.id)) {
            is ApiResult.Success -> {
                // A chosen category is sent also when it is equal, to count as the user's (CAT-1).
                val edit = stored.value.editTo(expense).copy(category = expense.category)
                expenses.edit(expense.id, edit)
            }
            is ApiResult.Failure -> {
                // The ID is taken but not by an expense of this user, or that one is deleted.
                if (stored.failure == ApiFailure.NotFound) {
                    state = state.copy(draft = state.draft.copy(id = newId()))
                }
                stored
            }
        }
    }

    /**
     * Shows what came of the save.
     *
     * @param result what came of it.
     * @throws kotlinx.serialization.SerializationException never: the draft can always be written.
     */
    private fun finish(result: ApiResult<Expense>) {
        when (result) {
            is ApiResult.Success -> {
                paymentModes.remember(state.draft.mode)
                saved.remove<String>(DRAFT)
                picker.forget()
                state = state.copy(saving = false, saved = true)
            }
            is ApiResult.Failure -> {
                state = state.failed(result.failure)
                keep()
                if (Field.COLLECTIONS in state.refused) viewModelScope.launch { loadTicks() }
            }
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
        if (state.saving || state.saved) return
        state = state.stillThere(now)
        keep()
    }

    /**
     * The draft from before Android ended the process.
     *
     * @return the draft, or `null` for a new form.
     * @throws kotlinx.serialization.SerializationException if the saved text is not a draft.
     */
    private fun restored(): ExpenseDraft? =
        saved.get<String>(DRAFT)?.let { Json.decodeFromString<ExpenseDraft>(it) }

    /**
     * An empty draft with a new ID and the last used payment mode (EXP-2).
     *
     * Throws no exceptions.
     *
     * @return the draft.
     */
    private fun newDraft() = ExpenseDraft(id = newId(), mode = paymentModes.lastUsed())

    /**
     * Makes the ID of a new expense.
     *
     * Throws no exceptions.
     *
     * @return a random UUID.
     */
    private fun newId() = UUID.randomUUID().toString()

    /** Writes the draft to the saved state. Throws no exceptions. */
    private fun keep() {
        saved[DRAFT] = Json.encodeToString(state.draft)
    }
}
