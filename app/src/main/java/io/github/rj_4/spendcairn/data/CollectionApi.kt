package io.github.rj_4.spendcairn.data

import java.time.LocalDate
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The server's endpoints for collections (design section 4). All need a session and the accepted
 * privacy notice.
 */
interface CollectionApi {
    /**
     * Lists the collections. A parameter that is `null` is not sent.
     *
     * @param period the period.
     * @param back how many years before the current one.
     * @param from first day of a custom period.
     * @param to last day of a custom period.
     * @param search words that the name must hold.
     * @param sort the order. Not sent means newest first.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/collections")
    suspend fun list(
        @Query("period") period: CollectionPeriod,
        @Query("back") back: Int?,
        @Query("from") from: LocalDate?,
        @Query("to") to: LocalDate?,
        @Query("search") search: String?,
        @Query("sort") sort: ExpenseSort?,
    ): Response<CollectionList>

    /**
     * Gets one collection.
     *
     * @param id its ID.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("api/v1/collections/{id}")
    suspend fun get(@Path("id") id: String): Response<CollectionDetails>

    /**
     * Creates a collection.
     *
     * @param collection its ID and name.
     * @return the whole response, so that errors can be read. 201 and 200 both carry it.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @POST("api/v1/collections")
    suspend fun create(@Body collection: NewCollection): Response<CollectionDetails>

    /**
     * Renames a collection.
     *
     * @param id its ID.
     * @param name the new name.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @PATCH("api/v1/collections/{id}")
    suspend fun rename(
        @Path("id") id: String,
        @Body name: CollectionName,
    ): Response<CollectionDetails>

    /**
     * Deletes a collection. Its expenses stay.
     *
     * @param id its ID.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     */
    @DELETE("api/v1/collections/{id}")
    suspend fun delete(@Path("id") id: String): Response<Unit>

    /**
     * Puts an expense into a collection.
     *
     * @param id ID of the collection.
     * @param expenseId ID of the expense.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @PUT("api/v1/collections/{id}/expenses/{expenseId}")
    suspend fun addExpense(
        @Path("id") id: String,
        @Path("expenseId") expenseId: String,
    ): Response<CollectionCount>

    /**
     * Takes an expense out of a collection.
     *
     * @param id ID of the collection.
     * @param expenseId ID of the expense.
     * @return the whole response, so that errors can be read.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @DELETE("api/v1/collections/{id}/expenses/{expenseId}")
    suspend fun removeExpense(
        @Path("id") id: String,
        @Path("expenseId") expenseId: String,
    ): Response<CollectionCount>
}
