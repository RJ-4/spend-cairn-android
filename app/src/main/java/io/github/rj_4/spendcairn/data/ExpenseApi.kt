package io.github.rj_4.spendcairn.data

import java.time.LocalDate
import java.time.YearMonth
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The server's endpoints for expenses and their totals (design section 4). All need a session and
 * the accepted privacy notice.
 */
interface ExpenseApi {
    /**
     * Adds an expense.
     *
     * @param expense the new expense.
     * @return the whole response, so that errors can be read. 201 and 200 both carry the expense.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @POST("api/v1/expenses")
    suspend fun add(@Body expense: NewExpense): Response<Expense>

    /**
     * Gets one expense.
     *
     * @param id ID of the expense.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/expenses/{id}")
    suspend fun get(@Path("id") id: String): Response<Expense>

    /**
     * Edits an expense.
     *
     * @param id ID of the expense.
     * @param edit the version and the changed fields.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @PATCH("api/v1/expenses/{id}")
    suspend fun edit(@Path("id") id: String, @Body edit: ExpenseEdit): Response<Expense>

    /**
     * Deletes an expense for good.
     *
     * @param id ID of the expense.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     */
    @DELETE("api/v1/expenses/{id}")
    suspend fun delete(@Path("id") id: String): Response<Unit>

    /**
     * Lists expenses with their totals. A parameter that is `null` or empty is not sent.
     *
     * @param period the period.
     * @param from first day of a custom period.
     * @param to last day of a custom period.
     * @param categories any of these matches.
     * @param search words that the description must hold.
     * @param cursor where a further page starts.
     * @param sort the order. Not sent means newest first.
     * @param back how many months or years before the current one, or `null` for the current one.
     * @param collection only expenses of this collection.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/expenses")
    suspend fun list(
        @Query("period") period: ListPeriod,
        @Query("from") from: LocalDate?,
        @Query("to") to: LocalDate?,
        @Query("category") categories: @JvmSuppressWildcards List<Category>,
        @Query("search") search: String?,
        @Query("cursor") cursor: String?,
        @Query("sort") sort: ExpenseSort?,
        @Query("back") back: Int?,
        @Query("collection") collection: String?,
    ): Response<ExpensePage>

    /**
     * Gets the totals of a period and of its categories. A parameter that is `null` is not sent.
     *
     * @param period the kind of period.
     * @param back how many periods before the current one, or `null` for the current one.
     * @param from first day of a custom period.
     * @param to last day of a custom period.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/reports/summary")
    suspend fun summary(
        @Query("period") period: SummaryPeriod,
        @Query("back") back: Int?,
        @Query("from") from: LocalDate?,
        @Query("to") to: LocalDate?,
    ): Response<Summary>

    /**
     * Gets a period's categories with their amounts and percentages. A parameter that is `null`
     * is not sent.
     *
     * @param period the period.
     * @param from first day of a custom period.
     * @param to last day of a custom period.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/reports/breakdown")
    suspend fun breakdown(
        @Query("period") period: ListPeriod,
        @Query("from") from: LocalDate?,
        @Query("to") to: LocalDate?,
    ): Response<Breakdown>

    /**
     * Gets the days of a month and the months of its year.
     *
     * @param month the month, or `null` for the current one.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/reports/trend")
    suspend fun trend(@Query("month") month: YearMonth?): Response<Trend>

    /**
     * Gets a month compared with another one.
     *
     * @param month the month, or `null` for the current one.
     * @param with the month to compare with, or `null` for the month before [month].
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/reports/comparison")
    suspend fun comparison(
        @Query("month") month: YearMonth?,
        @Query("with") with: YearMonth?,
    ): Response<Comparison>
}
