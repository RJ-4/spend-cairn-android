package io.github.rj_4.spendcairn.data

import java.io.IOException
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests login and logout against a fake server. */
class HttpAuthRepositoryTest : FakeServerTest() {
    /**
     * Builds the repository under test.
     *
     * Throws no exceptions.
     *
     * @param store where the token goes.
     * @return the repository.
     */
    private fun auth(store: TokenStore = tokens) =
        HttpAuthRepository(client().create(AuthApi::class.java), store)

    /**
     * Checks that the nonce is read.
     *
     * @throws AssertionError if the request or the value is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `AUTH-1 a nonce is asked for with POST`() {
        answer(200, """{"nonce":"made-up-nonce"}""")

        assertEquals(ApiResult.Success("made-up-nonce"), runBlocking { auth().newNonce() })

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/nonce", request.url.encodedPath)
    }

    /**
     * Checks that a refused nonce is a failure.
     *
     * @throws AssertionError if it is not.
     */
    @Test
    fun `AUTH-1 a refused nonce is a failure`() {
        answer(429, """{"code":"RATE_LIMITED"}""")

        assertEquals(
            ApiResult.Failure(ApiFailure.RateLimited(null)),
            runBlocking { auth().newNonce() },
        )
    }

    /**
     * Checks that a login stores the token that the server gave.
     *
     * @throws AssertionError if the token is not stored.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `AUTH-1 a login stores the session token`() {
        answer(200, """{"token":"made-up-token"}""")
        val auth = auth()

        assertFalse(runBlocking { auth.hasSession() })
        assertEquals(ApiResult.Success(Unit), runBlocking { auth.logIn("made-up-id-token") })

        assertTrue(runBlocking { auth.hasSession() })
        assertEquals("made-up-token", tokens.token)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/google", request.url.encodedPath)
        assertEquals("""{"idToken":"made-up-id-token"}""", request.body?.utf8())
    }

    /**
     * Checks that a refused login stores nothing.
     *
     * @throws AssertionError if something is stored.
     */
    @Test
    fun `AUTH-3 a refused login stores nothing`() {
        answer(403, """{"code":"NOT_OPEN"}""")

        val result = runBlocking { auth().logIn("made-up-id-token") }

        assertEquals(ApiResult.Failure(ApiFailure.NotOpen), result)
        assertNull(tokens.token)
    }

    /**
     * Checks that a token that the phone cannot store is a failure, not a crash.
     *
     * @throws AssertionError if the login counts as done.
     */
    @Test
    fun `a token that cannot be stored is a failure`() {
        answer(200, """{"token":"made-up-token"}""")
        val full = object : TokenStore by tokens {
            /**
             * Fails as a full phone would.
             *
             * @param token the token.
             * @throws IOException always.
             */
            override fun write(token: String) = throw IOException("No space left")
        }

        val result = runBlocking { auth(full).logIn("made-up-id-token") }

        assertEquals(ApiResult.Failure(ApiFailure.Other(null)), result)
    }

    /**
     * Checks that logout tells the server with the token and deletes it.
     *
     * @throws AssertionError if the server is not told or the token stays.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `AUTH-6 logout tells the server and deletes the token`() {
        tokens.token = "made-up-token"
        answer(204)

        runBlocking { auth().logOut() }

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/logout", request.url.encodedPath)
        assertEquals("Bearer made-up-token", request.headers["Authorization"])
        assertNull(tokens.token)
    }

    /**
     * Checks that the token is gone while the server has not answered yet, so that an app whose
     * process ends during the wait stays logged out. The fake server holds the request until an
     * answer is queued.
     *
     * @throws AssertionError if the token is still stored, or no request arrives.
     * @throws InterruptedException if interrupted while waiting for the request.
     */
    @Test
    fun `AUTH-6 logout deletes the token before the server answers`() = runBlocking {
        tokens.token = "made-up-token"
        val auth = HttpAuthRepository(
            client(Duration.ofSeconds(30)).create(AuthApi::class.java),
            tokens,
        )

        val logout = launch(Dispatchers.IO) { auth.logOut() }
        val request = server.takeRequest(10, TimeUnit.SECONDS)

        assertNotNull(request)
        assertNull(tokens.token)
        assertTrue(logout.isActive)
        answer(204)
        logout.join()
    }

    /**
     * Checks that the server is not asked to end a session when there is no token.
     *
     * @throws AssertionError if a request is sent.
     */
    @Test
    fun `AUTH-6 logout without a token does not ask the server`() {
        runBlocking { auth().logOut() }

        assertEquals(0, server.requestCount)
    }

    /**
     * Checks that the token is deleted although the server cannot be reached.
     *
     * @throws AssertionError if the token stays.
     */
    @Test
    fun `AUTH-6 logout deletes the token although the server cannot be reached`() {
        tokens.token = "made-up-token"
        val auth = auth()
        server.close()

        runBlocking { auth.logOut() }

        assertNull(tokens.token)
    }

    /**
     * Checks that the token is deleted although the server answers with an error.
     *
     * @throws AssertionError if the token stays.
     */
    @Test
    fun `AUTH-6 logout deletes the token although the server fails`() {
        tokens.token = "made-up-token"
        answer(500)

        runBlocking { auth().logOut() }

        assertNull(tokens.token)
    }
}
