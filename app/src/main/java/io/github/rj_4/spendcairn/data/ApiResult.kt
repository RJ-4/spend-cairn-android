package io.github.rj_4.spendcairn.data

import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.Response

/**
 * What came of one call to the server.
 *
 * @param T what a successful call gives.
 */
sealed interface ApiResult<out T> {
    /**
     * The server did what was asked.
     *
     * @param T type of the answer.
     * @property value the answer.
     */
    data class Success<out T>(val value: T) : ApiResult<T>

    /**
     * The call did not succeed.
     *
     * @property failure why it did not.
     */
    data class Failure(val failure: ApiFailure) : ApiResult<Nothing>
}

/** Why a call did not succeed, as far as the app treats the cases differently. */
sealed interface ApiFailure {
    /** The Google account is not on the list of allowed ones. */
    data object NotOpen : ApiFailure

    /**
     * This version of the app is too old for the server.
     *
     * @property minimumVersion oldest version that the server accepts, or `null` if it did not say.
     */
    data class UpdateRequired(val minimumVersion: String?) : ApiFailure

    /** The server could not be reached, or did not answer in time. */
    data object NoConnection : ApiFailure

    /** The session is missing, unknown or over. */
    data object Unauthenticated : ApiFailure

    /** The current privacy notice has to be accepted first. */
    data object NoticeRequired : ApiFailure

    /** The accepted privacy notice is no longer the current one. */
    data object NoticeOutdated : ApiFailure

    /**
     * Too many requests.
     *
     * @property retryAfterSeconds how long to wait, or `null` if the server did not say.
     */
    data class RateLimited(val retryAfterSeconds: Int?) : ApiFailure

    /**
     * The server refused an expense.
     *
     * @property errors one short message for each refused field, under the field's name in the
     *   request, such as `billAmount`. They can be shown to the user.
     */
    data class InvalidExpense(val errors: Map<String, String>) : ApiFailure

    /**
     * The server refused a new display name (PROF-1).
     *
     * @property message why, in words that can be shown to the user.
     */
    data class InvalidName(val message: String) : ApiFailure

    /** The expense was changed elsewhere since the version that the edit started from (EXP-7). */
    data object ExpenseChanged : ApiFailure

    /** The new expense's ID is already used by an expense with other values. */
    data object ExpenseIdConflict : ApiFailure

    /** Another collection of the user has this name, ignoring capitals (COL-1). */
    data object CollectionNameUsed : ApiFailure

    /** The user has as many collections as one may have (COL-1). */
    data object CollectionLimit : ApiFailure

    /** The new collection's ID is already used. */
    data object CollectionIdConflict : ApiFailure

    /**
     * The server refused a collection.
     *
     * @property errors one short message for each refused field, `name` or `id`.
     */
    data class InvalidCollection(val errors: Map<String, String>) : ApiFailure

    /** There is no such expense or collection, or no longer. */
    data object NotFound : ApiFailure

    /**
     * Anything else.
     *
     * @property code the server's error code, or `null` if it gave none.
     */
    data class Other(val code: String?) : ApiFailure
}

/** Reads and writes the JSON of the API. The server may add fields later, so unknown ones pass. */
internal val apiJson = Json { ignoreUnknownKeys = true }

/**
 * The parts of an RFC 9457 `problem+json` error that the app reads.
 *
 * @property code stable name of the error.
 * @property minimumVersion oldest accepted app version, only with `UPDATE_REQUIRED`.
 * @property errors message for each refused field, with `INVALID_EXPENSE`,
 *   `INVALID_COLLECTION` and `INVALID_REQUEST`.
 */
@Serializable
private data class Problem(
    val code: String? = null,
    val minimumVersion: String? = null,
    val errors: Map<String, String> = emptyMap(),
)

/**
 * Makes a call that answers with a body.
 *
 * @param T type of the body.
 * @param request the call.
 * @return the body, or why there is none.
 * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
 */
internal suspend fun <T : Any> apiCall(request: suspend () -> Response<T>): ApiResult<T> =
    answer(request) { body ->
        if (body == null) ApiResult.Failure(ApiFailure.Other(null)) else ApiResult.Success(body)
    }

/**
 * Makes a call whose answer has no body that matters.
 *
 * @param request the call.
 * @return success, or why the server did not do it.
 * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
 */
internal suspend fun apiCommand(request: suspend () -> Response<Unit>): ApiResult<Unit> =
    answer(request) { ApiResult.Success(Unit) }

/**
 * Makes a call and turns everything that can go wrong into a failure.
 *
 * @param T type of the body.
 * @param R type of the result.
 * @param request the call.
 * @param read turns the body of a successful answer into the result.
 * @return what [read] gives, or the failure.
 * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
 */
private suspend fun <T, R> answer(
    request: suspend () -> Response<T>,
    read: (T?) -> ApiResult<R>,
): ApiResult<R> = try {
    val response = request()
    if (response.isSuccessful) read(response.body()) else ApiResult.Failure(failureOf(response))
} catch (_: IOException) {
    ApiResult.Failure(ApiFailure.NoConnection)
} catch (_: SerializationException) {
    ApiResult.Failure(ApiFailure.Other(null))
}

/**
 * Says what an error answer means. The code decides. The status is used only where it can mean one
 * thing, so that an answer without a readable body is still understood.
 *
 * @param response an answer whose status is not a success.
 * @return the failure.
 * @throws java.io.IOException if the body cannot be read.
 */
private fun failureOf(response: Response<*>): ApiFailure {
    val text = response.errorBody()?.string().orEmpty()
    val problem = try {
        apiJson.decodeFromString<Problem>(text)
    } catch (_: SerializationException) {
        Problem()
    }
    val status = response.code()
    return when {
        problem.code == "UPDATE_REQUIRED" || status == 426 ->
            ApiFailure.UpdateRequired(problem.minimumVersion)
        problem.code == "RATE_LIMITED" || status == 429 ->
            ApiFailure.RateLimited(response.headers()["Retry-After"]?.toIntOrNull())
        // A refused Google login is also 401, but there is no session to end then.
        status == 401 && problem.code != "LOGIN_FAILED" -> ApiFailure.Unauthenticated
        problem.code == "NOT_OPEN" -> ApiFailure.NotOpen
        problem.code == "NOTICE_REQUIRED" -> ApiFailure.NoticeRequired
        problem.code == "NOTICE_OUTDATED" -> ApiFailure.NoticeOutdated
        problem.code == "INVALID_REQUEST" && "displayName" in problem.errors ->
            ApiFailure.InvalidName(problem.errors.getValue("displayName"))
        problem.code == "INVALID_EXPENSE" -> ApiFailure.InvalidExpense(problem.errors)
        problem.code == "EXPENSE_CHANGED" -> ApiFailure.ExpenseChanged
        problem.code == "EXPENSE_ID_CONFLICT" -> ApiFailure.ExpenseIdConflict
        problem.code == "COLLECTION_NAME_USED" -> ApiFailure.CollectionNameUsed
        problem.code == "COLLECTION_LIMIT" -> ApiFailure.CollectionLimit
        problem.code == "COLLECTION_ID_CONFLICT" -> ApiFailure.CollectionIdConflict
        problem.code == "INVALID_COLLECTION" -> ApiFailure.InvalidCollection(problem.errors)
        problem.code == "NOT_FOUND" -> ApiFailure.NotFound
        else -> ApiFailure.Other(problem.code)
    }
}
