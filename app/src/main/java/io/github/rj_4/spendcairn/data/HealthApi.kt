package io.github.rj_4.spendcairn.data

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET

/**
 * The server's health endpoint.
 */
interface HealthApi {
    /**
     * Asks the server how it is.
     *
     * @return the whole response, so that the caller can check the status code.
     * @throws java.io.IOException if the server cannot be reached or does not answer in time.
     * @throws kotlinx.serialization.SerializationException if a successful answer is not the
     *   expected JSON.
     */
    @GET("actuator/health")
    suspend fun health(): Response<HealthResponse>
}

/**
 * The body of the health answer. Other fields are ignored.
 *
 * @property status `UP` when the server works.
 */
@Serializable
data class HealthResponse(val status: String)
