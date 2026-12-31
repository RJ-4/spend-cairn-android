package io.github.rj_4.spendcairn.ui.profile

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.ui.expenseform.SaveProblem

/** What has to be typed to delete the account (PROF-3). */
internal const val DELETE_WORD = "DELETE"

/**
 * What Profile shows, apart from the display name, which the session holds.
 *
 * @property email the masked email address, or `null` while it is not known.
 * @property loading whether the profile is being asked for.
 * @property loadFailure why it could not be loaded, or `null`.
 * @property edit the screen that changes the display name, or `null` while it is closed.
 * @property notice the privacy notice, or `null` while it is closed.
 * @property expenseCount how many expenses the user has, or `null` while it is not known.
 * @property delete what is typed on the screen that deletes the account (PROF-3), or `null` while
 *   it is closed. It is not saved, so that the screen never comes back ready to delete.
 */
data class ProfileState(
    val email: String? = null,
    val loading: Boolean = false,
    val loadFailure: ApiFailure? = null,
    val edit: NameEdit? = null,
    val notice: NoticeView? = null,
    val expenseCount: Int? = null,
    val delete: String? = null,
) {
    /**
     * Whether [DELETE_WORD] is typed, in capital letters. Spaces around it are ignored, because a
     * keyboard adds one when its suggestion is tapped.
     */
    val deleteConfirmed: Boolean get() = delete?.trim() == DELETE_WORD
}

/**
 * The display name that is being changed.
 *
 * @property name what the field holds.
 * @property saving whether it is being sent.
 * @property problem why the last "Save" did not work, or `null`.
 */
data class NameEdit(
    val name: String,
    val saving: Boolean = false,
    val problem: NameProblem? = null,
)

/** Why a display name was not saved. */
sealed interface NameProblem {
    /** The field holds no name. */
    data object Missing : NameProblem

    /** The name has more than 50 characters. */
    data object TooLong : NameProblem

    /**
     * The server refused the name.
     *
     * @property message why, in the server's words.
     */
    data class Refused(val message: String) : NameProblem

    /**
     * The server did not say that it saved the name.
     *
     * @property problem why.
     */
    data class NotSaved(val problem: SaveProblem) : NameProblem
}

/** The privacy notice, as far as it has arrived. */
sealed interface NoticeView {
    /** It is being asked for. */
    data object Loading : NoticeView

    /**
     * It is there.
     *
     * @property notice the text.
     */
    data class Shown(val notice: Notice) : NoticeView

    /**
     * It could not be loaded.
     *
     * @property failure why.
     */
    data class Failed(val failure: ApiFailure) : NoticeView
}
