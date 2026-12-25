package io.github.rj_4.spendcairn.data

import java.io.IOException
import java.time.Duration
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Tells whether the server can be reached.
 */
fun interface ServerStatusRepository {
    /**
     * Asks the server once.
     *
     * @return `true` only if the server answered that it works.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     *   A server that cannot be reached is not an exception.
     */
    suspend fun isReachable(): Boolean
}

/**
 * Asks the server over HTTP. Only status 200 with `"status": "UP"` counts as reachable.
 *
 * @property api the health endpoint to call.
 */
class HttpServerStatusRepository(private val api: HealthApi) : ServerStatusRepository {
    /**
     * Asks the server once.
     *
     * @return `false` for another status code, another body, a timeout or no connection.
     * @throws kotlin.coroutines.cancellation.CancellationException if the caller is cancelled.
     */
    override suspend fun isReachable(): Boolean = try {
        val response = api.health()
        response.code() == 200 && response.body()?.status == "UP"
    } catch (_: IOException) {
        false
    } catch (_: SerializationException) {
        false
    }
}

/** How long one health check may take in total. */
private val HEALTH_TIMEOUT: Duration = Duration.ofSeconds(5)

/**
 * Builds the repository that talks to the server at an address.
 *
 * Redirects are not followed, so that a login page of a public Wi-Fi network does not look like the
 * server.
 *
 * @param serverUrl address of the server, ending with `/`.
 * @param timeout longest time one check may take.
 * @return a repository for that server.
 * @throws IllegalArgumentException if [serverUrl] is not an HTTP or HTTPS address ending with `/`.
 */
fun httpServerStatusRepository(
    serverUrl: String,
    timeout: Duration = HEALTH_TIMEOUT,
): ServerStatusRepository {
    val client = OkHttpClient.Builder()
        .callTimeout(timeout)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    // The server may add fields later, and old app versions must still understand it.
    val json = Json { ignoreUnknownKeys = true }
    val retrofit = Retrofit.Builder()
        .baseUrl(serverUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
    return HttpServerStatusRepository(retrofit.create(HealthApi::class.java))
}
