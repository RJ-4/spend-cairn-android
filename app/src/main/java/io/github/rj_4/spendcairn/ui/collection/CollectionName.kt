package io.github.rj_4.spendcairn.ui.collection

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.MAX_COLLECTION_NAME

/** Why a name was not saved. */
sealed interface NameProblem {
    /**
     * Another collection of the user has the name (COL-1).
     *
     * @property name the refused name.
     */
    data class Used(val name: String) : NameProblem

    /** The user has as many collections as are allowed (COL-1). */
    data object Limit : NameProblem

    /**
     * The server refused the name for another rule.
     *
     * @property reason what the server says about it, or `null`.
     */
    data class Refused(val reason: String?) : NameProblem

    /**
     * The call did not succeed.
     *
     * @property failure why it did not.
     */
    data class Failed(val failure: ApiFailure) : NameProblem
}

/**
 * The problem that a refused or failed save shows.
 *
 * Throws no exceptions.
 *
 * @param name the name that was sent.
 * @return what to say.
 */
internal fun ApiFailure.nameProblem(name: String): NameProblem = when (this) {
    ApiFailure.CollectionNameUsed -> NameProblem.Used(name)
    ApiFailure.CollectionLimit -> NameProblem.Limit
    is ApiFailure.InvalidCollection -> NameProblem.Refused(errors["name"])
    else -> NameProblem.Failed(this)
}

/**
 * What the field of a name keeps: at most [MAX_COLLECTION_NAME] characters, counted as the server
 * counts them, so that a character of two halves is never cut in two.
 *
 * Throws no exceptions.
 *
 * @param text the text of the field.
 * @return the text, cut if it was longer.
 */
internal fun limitName(text: String): String =
    if (text.codePointCount(0, text.length) <= MAX_COLLECTION_NAME) {
        text
    } else {
        text.substring(0, text.offsetByCodePoints(0, MAX_COLLECTION_NAME))
    }
