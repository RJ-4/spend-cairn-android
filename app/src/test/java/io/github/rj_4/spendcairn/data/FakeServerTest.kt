package io.github.rj_4.spendcairn.data

import java.time.Duration
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Before

/**
 * A token store that keeps the token in memory.
 *
 * @property token the stored token.
 */
class MemoryTokenStore(var token: String? = null) : TokenStore {
    /**
     * Reads the token.
     *
     * Throws no exceptions.
     *
     * @return [token].
     */
    override fun read(): String? = token

    /**
     * Stores a token.
     *
     * Throws no exceptions.
     *
     * @param token the token.
     */
    override fun write(token: String) {
        this.token = token
    }

    /** Forgets the token. Throws no exceptions. */
    override fun clear() {
        token = null
    }
}

/** Base of the tests that run the API client against a real HTTP server on this computer. */
abstract class FakeServerTest {
    /** The fake server. */
    protected val server = MockWebServer()

    /** The token store that the client reads. */
    protected val tokens = MemoryTokenStore()

    /**
     * Starts the fake server.
     *
     * @throws java.io.IOException if no port is free.
     */
    @Before
    fun startServer() = server.start()

    /** Stops the fake server. Throws no exceptions. */
    @After
    fun stopServer() = server.close()

    /**
     * Builds the API client for the fake server.
     *
     * The limit is only there so that a broken test ends. The first call of a test run loads much
     * of OkHttp and Retrofit: its test took 0.6 to 0.8 s on an idle PC and 2.9 s with a slowed
     * JVM, so a short limit fails on a busy PC. Give a short one only in a test whose call gets no
     * answer.
     *
     * Throws no exceptions.
     *
     * @param timeout longest time one call may take.
     * @return the client.
     */
    protected fun client(timeout: Duration = Duration.ofSeconds(30)) = apiClient(
        server.url("/").toString(),
        "0.1.0-debug",
        tokens,
        timeout,
    )

    /**
     * Lets the server give an answer to the next request.
     *
     * Throws no exceptions.
     *
     * @param code HTTP status code.
     * @param body text of the answer.
     * @param headers further headers, as name and value.
     */
    protected fun answer(code: Int, body: String = "", vararg headers: Pair<String, String>) {
        val response = MockResponse.Builder().code(code).body(body)
        headers.forEach { (name, value) -> response.addHeader(name, value) }
        server.enqueue(response.build())
    }
}
