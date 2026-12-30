package io.github.rj_4.spendcairn.data

import java.time.Duration
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** How long one call to the API may take in total. */
private val API_TIMEOUT: Duration = Duration.ofSeconds(15)

/**
 * Builds the client of the server's API. Every request carries the app's version, and the session
 * token while one is stored, unless the call names its own.
 *
 * Redirects are not followed, so that the token is never sent on to another address.
 *
 * @param serverUrl address of the server, ending with `/`.
 * @param appVersion version name of the app, for the `X-App-Version` header.
 * @param tokens where the session token is stored.
 * @param timeout longest time one call may take.
 * @return the client that creates the API interfaces.
 * @throws IllegalArgumentException if [serverUrl] is not an HTTP or HTTPS address ending with `/`.
 */
fun apiClient(
    serverUrl: String,
    appVersion: String,
    tokens: TokenStore,
    timeout: Duration = API_TIMEOUT,
): Retrofit {
    val client = OkHttpClient.Builder()
        .callTimeout(timeout)
        .followRedirects(false)
        .followSslRedirects(false)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder().header("X-App-Version", appVersion)
            if (chain.request().header("Authorization") == null) {
                tokens.read()?.let { request.header("Authorization", "Bearer $it") }
            }
            chain.proceed(request.build())
        }
        .build()
    return Retrofit.Builder()
        .baseUrl(serverUrl)
        .client(client)
        .addConverterFactory(apiJson.asConverterFactory("application/json".toMediaType()))
        .build()
}
