package io.github.rj_4.spendcairn.data

import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Tests the repository against a real HTTP server on this computer. */
class HttpServerStatusRepositoryTest {
    private val server = MockWebServer()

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
     * Asks the fake server once.
     *
     * Throws no exceptions.
     *
     * @return what the repository says.
     */
    private fun ask(): Boolean = runBlocking {
        httpServerStatusRepository(server.url("/").toString(), Duration.ofMillis(500)).isReachable()
    }

    /**
     * Lets the server give one answer, and asks.
     *
     * Throws no exceptions.
     *
     * @param code HTTP status code of the answer.
     * @param body text of the answer.
     * @return what the repository says.
     */
    private fun askWhenServerAnswers(code: Int, body: String): Boolean {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
        return ask()
    }

    /**
     * Checks that status 200 with UP is reachable.
     *
     * @throws AssertionError if the expected answer is not accepted.
     */
    @Test
    fun `APP-3 status 200 with UP is reachable`() {
        assertTrue(askWhenServerAnswers(200, """{"status":"UP"}"""))
        assertEquals("/actuator/health", server.takeRequest().url.encodedPath)
    }

    /**
     * Checks that other fields in the answer are ignored.
     *
     * @throws AssertionError if a new field in the answer is not ignored.
     */
    @Test
    fun `APP-3 other fields in the answer are ignored`() {
        assertTrue(askWhenServerAnswers(200, """{"status":"UP","groups":["liveness"]}"""))
    }

    /**
     * Checks that another status in the body is not reachable.
     *
     * @throws AssertionError if a server that says it is down counts as reachable.
     */
    @Test
    fun `APP-3 another status in the body is not reachable`() {
        assertFalse(askWhenServerAnswers(200, """{"status":"DOWN"}"""))
    }

    /**
     * Checks that other status codes are not reachable, even with a good body.
     *
     * @throws AssertionError if an answer without status 200 counts as reachable.
     */
    @Test
    fun `APP-3 other status codes are not reachable, even with a good body`() {
        for (code in listOf(201, 404, 500, 503)) {
            assertFalse("status $code", askWhenServerAnswers(code, """{"status":"UP"}"""))
        }
    }

    /**
     * Checks that a wrong body is not reachable.
     *
     * @throws AssertionError if a wrong body counts as reachable.
     */
    @Test
    fun `APP-3 a wrong body is not reachable`() {
        for (body in listOf("", "<html>Log in to the Wi-Fi</html>", "{}", "[]", """{"status":null}""")) {
            assertFalse("body $body", askWhenServerAnswers(200, body))
        }
    }

    /**
     * Checks that a redirect is not followed.
     *
     * @throws AssertionError if a redirect is followed.
     */
    @Test
    fun `APP-3 a redirect is not followed`() {
        server.enqueue(MockResponse.Builder().code(302).addHeader("Location", "/login").build())
        server.enqueue(MockResponse.Builder().code(200).body("""{"status":"UP"}""").build())

        assertFalse(ask())
        assertEquals(1, server.requestCount)
    }

    /**
     * Checks that a timeout is not reachable.
     *
     * @throws AssertionError if a server that answers too late counts as reachable.
     */
    @Test
    fun `APP-3 a timeout is not reachable`() {
        server.enqueue(
            MockResponse.Builder()
                .headersDelay(2, TimeUnit.SECONDS)
                .body("""{"status":"UP"}""")
                .build(),
        )

        assertFalse(ask())
    }

    /**
     * Checks that a stopped server is not reachable.
     *
     * @throws AssertionError if a stopped server counts as reachable.
     */
    @Test
    fun `APP-3 a stopped server is not reachable`() {
        val url = server.url("/").toString()
        server.close()

        assertFalse(runBlocking { httpServerStatusRepository(url).isReachable() })
    }
}
