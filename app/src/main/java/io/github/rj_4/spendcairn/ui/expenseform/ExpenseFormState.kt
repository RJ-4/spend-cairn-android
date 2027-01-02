package io.github.rj_4.spendcairn.ui.expenseform

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.CollectionRow
import java.time.LocalDate

/** Why a save did not work, when it is not about one field. */
enum class SaveProblem {
    NO_CONNECTION,
    TOO_MANY_TRIES,
    OTHER,
}

/**
 * What the form screen shows, for a new expense and for a stored one. Its functions are what both
 * forms do with it.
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
 * @property saved whether the expense is stored, so that the form for a new one can close.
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

    /**
     * Takes over what the user typed or chose. A message of the server about a field goes when the
     * field changes.
     *
     * Throws no exceptions.
     *
     * @param edit turns the draft into the new one.
     * @param now the date in India.
     * @return the new state.
     */
    fun changed(edit: (ExpenseDraft) -> ExpenseDraft, now: LocalDate): ExpenseFormState {
        val after = edit(draft)
        return copy(
            draft = after,
            today = now,
            refused = refused.filterKeys { it.valueIn(draft) == it.valueIn(after) },
        )
    }

    /**
     * Takes the ticks from collections that are gone, after the server refused one. What was said
     * about it stays.
     *
     * Throws no exceptions.
     *
     * @param now the user's collections as they are now.
     * @return the new state.
     */
    fun stillThere(now: List<CollectionRow>): ExpenseFormState {
        val names = now.associate { it.id to it.name }
        val left = draft.collections.mapNotNull { ticked ->
            names[ticked.id]?.let { ticked.copy(name = it) }
        }
        return copy(draft = draft.copy(collections = left))
    }

    /**
     * Answers a tap on "Save" or "Retry". Invalid values are shown and nothing is to be sent
     * (EXP-5). Otherwise the state is [saving], and the day is fixed, because a retry after
     * midnight must send the same one.
     *
     * Throws no exceptions.
     *
     * @param now the date in India.
     * @return the new state.
     */
    fun tapped(now: LocalDate): ExpenseFormState {
        val checked = copy(today = now, tried = true, refused = emptyMap(), problem = null)
        if (draft.problems().isNotEmpty()) return checked.copy(refusals = refusals + 1)
        return checked.copy(draft = draft.copy(date = draft.date ?: now), saving = true)
    }

    /**
     * Keeps what was typed and says why it is not saved (APP-3). The server's messages go to their
     * fields, and collapsed ones are opened. A failure that concerns the session needs nothing
     * here, because the session leaves this screen.
     *
     * Throws no exceptions.
     *
     * @param failure why the save did not work.
     * @return the new state.
     */
    fun failed(failure: ApiFailure): ExpenseFormState {
        val messages = (failure as? ApiFailure.InvalidExpense)?.errors.orEmpty()
        val refused = Field.entries.filter { it.inRequest in messages }
            .associateWith {
                // The server refuses only a collection that the user no longer has.
                if (it == Field.COLLECTIONS) FieldProblem.CollectionsGone
                else FieldProblem.Server(messages.getValue(it.inRequest))
            }
        val problem = when (failure) {
            ApiFailure.NoConnection -> SaveProblem.NO_CONNECTION
            is ApiFailure.RateLimited -> SaveProblem.TOO_MANY_TRIES
            ApiFailure.Unauthenticated, ApiFailure.NoticeRequired, is ApiFailure.UpdateRequired ->
                null
            // A refusal that names no field of the form must still be said.
            is ApiFailure.InvalidExpense -> SaveProblem.OTHER.takeIf { refused.isEmpty() }
            else -> SaveProblem.OTHER
        }
        return copy(
            draft = draft.copy(expanded = draft.expanded || refused.keys.any { it.collapsed }),
            refused = refused,
            refusals = refusals + if (refused.isEmpty()) 0 else 1,
            saving = false,
            problem = problem,
        )
    }
}
