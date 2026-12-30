package io.github.rj_4.spendcairn.ui.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.ProfileRepository
import io.github.rj_4.spendcairn.ui.expenseform.SaveProblem
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Key of the typed display name in the saved state. It is there while its screen is open. */
internal const val NAME_KEY = "profileName"

/** Key in the saved state that is there while the screen that deletes the account is open. */
internal const val DELETE_KEY = "profileDelete"

/** The most characters of a display name, counted as code points (PROF-1). */
private const val LONGEST_NAME = 50

/**
 * The logic of Profile and of the screens that it opens. Each opening of Profile has its own
 * one, which asks for the profile at once.
 *
 * The deletion itself is not sent here: it ends the session, so the session does it.
 *
 * The display name itself is not held here: the session has it, and learns a new one from
 * [ProfileRepository.names].
 *
 * @property profiles reads and changes the profile.
 * @property saved saved state that logout empties. It keeps the typed name when Android ends the
 *   process, and that the screen that deletes the account is open.
 */
class ProfileViewModel(
    private val profiles: ProfileRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {
    /** What to show. */
    var state by mutableStateOf(
        ProfileState(
            edit = saved.get<String>(NAME_KEY)?.let { NameEdit(it) },
            delete = if (saved.get<Boolean>(DELETE_KEY) == true) "" else null,
        ),
    )
        private set

    private var loading: Job? = null
    private var loaded = false
    private var noticeLoading: Job? = null

    init {
        load()
    }

    /**
     * Asks for the profile, at the start and for "Retry". Nothing happens while it is being asked
     * for.
     *
     * Throws no exceptions.
     */
    fun load() {
        if (loading?.isActive == true) return
        state = state.copy(loading = true, loadFailure = null)
        loading = viewModelScope.launch {
            when (val answer = profiles.profile()) {
                is ApiResult.Success -> {
                    loaded = true
                    state = state.copy(
                        email = answer.value.email,
                        expenseCount = answer.value.expenseCount,
                        loading = false,
                    )
                }
                is ApiResult.Failure ->
                    state = state.copy(loading = false, loadFailure = answer.failure)
            }
        }
    }

    /**
     * Opens the screen that deletes the account, and asks for the profile again, so that the
     * number of expenses on it is the current one (PROF-3).
     *
     * Throws no exceptions.
     */
    fun openDelete() {
        saved[DELETE_KEY] = true
        loading?.cancel()
        state = state.copy(delete = "", expenseCount = null)
        load()
    }

    /**
     * Takes what the user typed to delete the account.
     *
     * Throws no exceptions.
     *
     * @param text the whole text of the field.
     */
    fun typeDelete(text: String) {
        if (state.delete == null) return
        state = state.copy(delete = text)
    }

    /**
     * Closes the screen that deletes the account and forgets what was typed there.
     *
     * Throws no exceptions.
     */
    fun closeDelete() {
        saved.remove<Boolean>(DELETE_KEY)
        state = state.copy(delete = null)
    }

    /**
     * Opens the screen that changes the display name.
     *
     * Throws no exceptions.
     *
     * @param current the name that the user has now.
     */
    fun editName(current: String) {
        saved[NAME_KEY] = current
        state = state.copy(edit = NameEdit(current))
    }

    /**
     * Takes what the user typed. Nothing changes while the name is being sent.
     *
     * Throws no exceptions.
     *
     * @param text the whole text of the field.
     */
    fun type(text: String) {
        val edit = state.edit ?: return
        if (edit.saving) return
        saved[NAME_KEY] = text
        state = state.copy(edit = NameEdit(text))
    }

    /**
     * Closes the screen of the name and forgets what was typed. It cannot be closed while the
     * name is being sent. The profile is asked for again when it never arrived, or when the
     * server may have stored a name that it did not answer for.
     *
     * Throws no exceptions.
     */
    fun closeName() {
        if (state.edit?.saving != false) return
        saved.remove<String>(NAME_KEY)
        state = state.copy(edit = null)
        if (!loaded) load()
    }

    /**
     * Sends the typed name, without the spaces around it. A name that is empty or longer than 50
     * characters is not sent (PROF-1). The server has the last word.
     *
     * Throws no exceptions.
     */
    fun saveName() {
        val edit = state.edit ?: return
        if (edit.saving) return
        val name = edit.name.trim()
        val problem = when {
            name.isEmpty() -> NameProblem.Missing
            name.codePointCount(0, name.length) > LONGEST_NAME -> NameProblem.TooLong
            else -> null
        }
        if (problem != null) {
            state = state.copy(edit = edit.copy(problem = problem))
            return
        }
        // An answer that was asked for before the save could bring the old name back.
        loading?.cancel()
        state = state.copy(
            loading = false,
            edit = edit.copy(saving = true, problem = null),
        )
        viewModelScope.launch {
            when (val answer = profiles.rename(name)) {
                is ApiResult.Success -> {
                    loaded = true
                    saved.remove<String>(NAME_KEY)
                    state = state.copy(email = answer.value.email, loadFailure = null, edit = null)
                }
                is ApiResult.Failure -> {
                    // The server may have stored the name, so what is shown may be old.
                    val failure = answer.failure
                    if (failure == ApiFailure.NoConnection || failure is ApiFailure.Other) {
                        loaded = false
                    }
                    state = state.copy(
                        edit = edit.copy(saving = false, problem = problemOf(failure)),
                    )
                }
            }
        }
    }

    /**
     * Says what a failed save means for the screen.
     *
     * Throws no exceptions.
     *
     * @param failure why the name was not saved.
     * @return the problem.
     */
    private fun problemOf(failure: ApiFailure): NameProblem = when (failure) {
        is ApiFailure.InvalidName -> NameProblem.Refused(failure.message)
        ApiFailure.NoConnection -> NameProblem.NotSaved(SaveProblem.NO_CONNECTION)
        is ApiFailure.RateLimited -> NameProblem.NotSaved(SaveProblem.TOO_MANY_TRIES)
        else -> NameProblem.NotSaved(SaveProblem.OTHER)
    }

    /**
     * Opens the privacy notice and asks for its current text (PROF-2), also for "Retry". A notice
     * without a title or without text counts as not loaded.
     *
     * Throws no exceptions.
     */
    fun openNotice() {
        noticeLoading?.cancel()
        state = state.copy(notice = NoticeView.Loading)
        noticeLoading = viewModelScope.launch {
            val view = when (val answer = profiles.notice()) {
                is ApiResult.Success -> {
                    val notice = answer.value
                    if (notice.title.isBlank() || notice.paragraphs.all { it.isBlank() }) {
                        NoticeView.Failed(ApiFailure.Other(null))
                    } else {
                        NoticeView.Shown(notice)
                    }
                }
                is ApiResult.Failure -> NoticeView.Failed(answer.failure)
            }
            state = state.copy(notice = view)
        }
    }

    /** Closes the privacy notice. Throws no exceptions. */
    fun closeNotice() {
        noticeLoading?.cancel()
        state = state.copy(notice = null)
    }
}
