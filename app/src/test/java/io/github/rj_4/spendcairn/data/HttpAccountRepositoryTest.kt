package io.github.rj_4.spendcairn.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests the calls about the account and the notice, and how errors of any call are read. */
class HttpAccountRepositoryTest : FakeServerTest() {
    /**
     * Builds the repository under test.
     *
     * Throws no exceptions.
     *
     * @return the repository.
     */
    private fun accounts() = HttpAccountRepository(client().create(AccountApi::class.java))

    /**
     * Lets the server answer with an error and asks who is logged in.
     *
     * Throws no exceptions.
     *
     * @param status HTTP status code.
     * @param body text of the answer.
     * @param headers further headers.
     * @return the failure that the app reads.
     */
    private fun failureFor(
        status: Int,
        body: String,
        vararg headers: Pair<String, String>,
    ): ApiFailure {
        answer(status, body, *headers)
        return (runBlocking { accounts().me() } as ApiResult.Failure).failure
    }

    /**
     * Checks the path, the version header and the token of a logged-in request.
     *
     * @throws AssertionError if the request or the answer is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `APP-2 a request carries the app version and the session token`() {
        tokens.token = "made-up-token"
        answer(200, """{"displayName":"Asha","noticeVersion":2,"acceptedNoticeVersion":1}""")

        val result = runBlocking { accounts().me() }

        assertEquals(ApiResult.Success(Account("Asha", 2, 1)), result)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/me", request.url.encodedPath)
        assertEquals("0.1.0-debug", request.headers["X-App-Version"])
        assertEquals("Bearer made-up-token", request.headers["Authorization"])
    }

    /**
     * Checks that without a stored token no Authorization header is sent.
     *
     * @throws AssertionError if the header is sent.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `AUTH-6 without a token no authorization is sent`() {
        answer(200, """{"version":1,"title":"Privacy","paragraphs":["One.","Two."]}""")

        val result = runBlocking { accounts().notice() }

        assertEquals(ApiResult.Success(Notice(1, "Privacy", listOf("One.", "Two."))), result)
        val request = server.takeRequest()
        assertEquals("/api/v1/notice", request.url.encodedPath)
        assertEquals("0.1.0-debug", request.headers["X-App-Version"])
        assertNull(request.headers["Authorization"])
    }

    /**
     * Checks that new fields pass and that the notice fields may be missing.
     *
     * @throws AssertionError if the answer is not read.
     */
    @Test
    fun `unknown fields are ignored and notice versions may be missing`() {
        answer(200, """{"displayName":"Asha","role":"user"}""")

        assertEquals(ApiResult.Success(Account("Asha")), runBlocking { accounts().me() })
    }

    /**
     * Checks the body of an acceptance.
     *
     * @throws AssertionError if the version or the age confirmation is missing.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `AUTH-5 acceptance sends the version and the age confirmation`() {
        answer(204)

        assertEquals(ApiResult.Success(Unit), runBlocking { accounts().acceptNotice(3) })

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/me/notice-acceptance", request.url.encodedPath)
        assertEquals("""{"version":3,"adult":true}""", request.body?.utf8())
    }

    /**
     * Checks every error code of the contract that the app treats by itself.
     *
     * @throws AssertionError if a code is read wrongly.
     */
    @Test
    fun `the error codes are read into typed failures`() {
        val cases = listOf(
            Triple(401, "UNAUTHENTICATED", ApiFailure.Unauthenticated),
            Triple(403, "NOT_OPEN", ApiFailure.NotOpen),
            Triple(403, "NOTICE_REQUIRED", ApiFailure.NoticeRequired),
            Triple(409, "NOTICE_OUTDATED", ApiFailure.NoticeOutdated),
            Triple(429, "RATE_LIMITED", ApiFailure.RateLimited(null)),
            Triple(401, "LOGIN_FAILED", ApiFailure.Other("LOGIN_FAILED")),
            Triple(403, "BLOCKED", ApiFailure.Other("BLOCKED")),
            Triple(400, "INVALID_REQUEST", ApiFailure.Other("INVALID_REQUEST")),
        )
        for ((status, code, expected) in cases) {
            val body = """{"type":"about:blank","title":"x","status":$status,"code":"$code"}"""
            assertEquals(code, expected, failureFor(status, body))
        }
    }

    /**
     * Checks that the minimum version comes with "update required".
     *
     * @throws AssertionError if it is lost.
     */
    @Test
    fun `APP-2 update required carries the minimum version`() {
        val body = """{"status":426,"code":"UPDATE_REQUIRED","minimumVersion":"1.2.0"}"""

        assertEquals(ApiFailure.UpdateRequired("1.2.0"), failureFor(426, body))
        assertEquals(ApiFailure.UpdateRequired(null), failureFor(426, ""))
    }

    /**
     * Checks that the waiting time of a rate limit is read.
     *
     * @throws AssertionError if it is lost.
     */
    @Test
    fun `LIM-1 a rate limit carries the waiting time`() {
        val body = """{"code":"RATE_LIMITED"}"""

        assertEquals(ApiFailure.RateLimited(30), failureFor(429, body, "Retry-After" to "30"))
    }

    /**
     * Checks errors without a readable body.
     *
     * @throws AssertionError if one is read as something else.
     */
    @Test
    fun `an error without a readable body is still a failure`() {
        assertEquals(ApiFailure.Unauthenticated, failureFor(401, ""))
        assertEquals(ApiFailure.RateLimited(null), failureFor(429, "slow down"))
        assertEquals(ApiFailure.Other(null), failureFor(500, "<html>Error</html>"))
        assertEquals(ApiFailure.Other(null), failureFor(403, """{"title":"no code"}"""))
    }

    /**
     * Checks that a redirect is not followed, so that the token goes nowhere else.
     *
     * @throws AssertionError if it is followed.
     */
    @Test
    fun `a redirect is not followed`() {
        tokens.token = "made-up-token"
        answer(302, "", "Location" to "/elsewhere")
        answer(200, """{"displayName":"Elsewhere"}""")

        assertEquals(ApiResult.Failure(ApiFailure.Other(null)), runBlocking { accounts().me() })
        assertEquals(1, server.requestCount)
    }

    /**
     * Checks that a successful answer that is not what was expected is a failure.
     *
     * @throws AssertionError if it counts as success.
     */
    @Test
    fun `a wrong successful answer is a failure`() {
        for (body in listOf("", "{}", "<html>Log in to the Wi-Fi</html>")) {
            assertEquals(body, ApiFailure.Other(null), failureFor(200, body))
        }
    }

    /**
     * Checks that a server that cannot be reached is "no connection".
     *
     * @throws AssertionError if it is read as something else.
     */
    @Test
    fun `APP-3 a server that cannot be reached is no connection`() {
        val accounts = accounts()
        server.close()

        val result = runBlocking { accounts.me() }

        assertEquals(ApiResult.Failure(ApiFailure.NoConnection), result)
    }

    /**
     * The deletion is a DELETE without a body, and 204 means that it happened. A 401 and an error
     * of the server are read as what they are.
     *
     * @throws AssertionError if the request or an answer is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `PROF-3 the account is deleted with a DELETE without a body`() {
        // A newer token on the phone is not the one that is sent.
        tokens.token = "a-newer-made-up-token"
        answer(204)
        answer(401, """{"code":"UNAUTHENTICATED"}""")
        answer(500, """{"code":"INTERNAL_SERVER_ERROR"}""")

        assertEquals(ApiResult.Success(Unit), runBlocking { accounts().delete("made-up-token") })
        assertEquals(
            ApiResult.Failure(ApiFailure.Unauthenticated),
            runBlocking { accounts().delete("made-up-token") },
        )
        assertEquals(
            ApiResult.Failure(ApiFailure.Other("INTERNAL_SERVER_ERROR")),
            runBlocking { accounts().delete("made-up-token") },
        )

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/api/v1/me", request.url.encodedPath)
        assertEquals("Bearer made-up-token", request.headers["Authorization"])
        assertEquals(0L, request.bodySize)
    }
}
