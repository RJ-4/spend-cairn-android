package io.github.rj_4.spendcairn.ui.expenseform

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.NewExpense
import io.github.rj_4.spendcairn.data.PaymentModeStore
import io.github.rj_4.spendcairn.data.editTo
import io.github.rj_4.spendcairn.data.todayInIndia
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** Key of the draft in the saved state. */
private const val DRAFT = "expenseDraft"

/** Why a save did not work, when it is not about one field. */
enum class SaveProblem {
    NO_CONNECTION,
    TOO_MANY_TRIES,
    OTHER,
}

/**
 * What the form screen shows.
 *
 * @property draft what the form holds.
 * @property today the date in India, which says what "Today" and "Yesterday" are.
 * @property tried whether "Save" was tapped, after which the app's own checks are shown.
 * @property refused what the server said about fields that have not changed since.
 * @property refusals how often "Save" was refused because of a field. The screen scrolls to the
 *   first message each time it goes up, and only then.
 * @property saving whether the expense is being sent. Nothing can be changed then, so that what is
 *   saved is what is seen.
 * @property problem why the last try did not work, or `null`.
 * @property saved whether the expense is stored, so that the form can close.
 */
data class ExpenseFormState(
    val draft: ExpenseDraft,
    val today: LocalDate,
    val tried: Boolean = false,
    val refused: Map<Field, FieldProblem> = emptyMap(),
    val refusals: Int = 0,
    val saving: Boolean = false,
    val problem: SaveProblem? = null,
    val saved: Boolean = false,
) {
    /** What is said next to the fields (EXP-5). */
    val problems: Map<Field, FieldProblem>
        get() = if (tried) draft.problems() + refused else refused
}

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
 * @property saved saved state that outlives the process. It must be emptied at logout.
 * @property paymentModes remembers the last used payment mode (EXP-2).
 * @property clock gives the current moment. Tests replace it.
 */
class ExpenseFormViewModel(
    private val expenses: ExpenseRepository,
    private val saved: SavedStateHandle,
    private val paymentModes: PaymentModeStore,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {
    /** What the screen shows. */
    var state by mutableStateOf(ExpenseFormState(restored() ?: newDraft(), todayInIndia(clock)))
        private set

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
        val before = state.draft
        val after = edit(before)
        state = state.copy(
            draft = after,
            today = todayInIndia(clock),
            refused = state.refused.filterKeys { it.valueIn(before) == it.valueIn(after) },
        )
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
     * (EXP-10). Invalid values are shown and nothing is sent (EXP-5).
     *
     * Throws no exceptions.
     */
    fun save() {
        if (state.saving || state.saved) return
        val today = todayInIndia(clock)
        val checked = state.copy(today = today, tried = true, refused = emptyMap(), problem = null)
        if (state.draft.problems().isNotEmpty()) {
            state = checked.copy(refusals = state.refusals + 1)
            return
        }
        // From now on the day is fixed: a retry after midnight must send the same one.
        val draft = state.draft.copy(date = state.draft.date ?: today)
        state = checked.copy(draft = draft, saving = true)
        keep()
        viewModelScope.launch { finish(send(draft.toExpense(today))) }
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
                state = state.copy(saving = false, saved = true)
            }
            is ApiResult.Failure -> failed(result.failure)
        }
    }

    /**
     * Keeps what was typed and says why it is not saved (APP-3). The server's messages go to their
     * fields, and collapsed ones are opened. A failure that concerns the session needs nothing
     * here, because the session leaves this screen.
     *
     * Throws no exceptions.
     *
     * @param failure why the save did not work.
     */
    private fun failed(failure: ApiFailure) {
        val messages = (failure as? ApiFailure.InvalidExpense)?.errors.orEmpty()
        val refused = Field.entries.filter { it.inRequest in messages }
            .associateWith { FieldProblem.Server(messages.getValue(it.inRequest)) }
        val problem = when (failure) {
            ApiFailure.NoConnection -> SaveProblem.NO_CONNECTION
            is ApiFailure.RateLimited -> SaveProblem.TOO_MANY_TRIES
            ApiFailure.Unauthenticated, ApiFailure.NoticeRequired, is ApiFailure.UpdateRequired ->
                null
            // A refusal that names no field of the form must still be said.
            is ApiFailure.InvalidExpense -> SaveProblem.OTHER.takeIf { refused.isEmpty() }
            else -> SaveProblem.OTHER
        }
        val draft = state.draft
        state = state.copy(
            draft = draft.copy(expanded = draft.expanded || refused.keys.any { it.collapsed }),
            refused = refused,
            refusals = state.refusals + if (refused.isEmpty()) 0 else 1,
            saving = false,
            problem = problem,
        )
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
