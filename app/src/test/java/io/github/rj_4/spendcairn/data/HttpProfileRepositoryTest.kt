package io.github.rj_4.spendcairn.data

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests the calls of the Profile screen. */
class HttpProfileRepositoryTest : FakeServerTest() {
    /**
     * Builds the repository under test.
     *
     * Throws no exceptions.
     *
     * @return the repository.
     */
    private fun profiles() = HttpProfileRepository(client().create(AccountApi::class.java))

    /**
     * The profile is read with the masked email address and the number of expenses, and its name
     * is passed on.
     *
     * @throws AssertionError if something is not read.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `PROF-1 the profile is read and its name passed on`() = runBlocking {
        val repository = profiles()
        answer(
            200,
            """{"displayName":"Asha","email":"as***@example.com","expenseCount":3,""" +
                """"noticeVersion":1,"acceptedNoticeVersion":1}""",
        )
        val name = async(start = CoroutineStart.UNDISPATCHED) { repository.names.first() }

        val result = repository.profile()

        assertEquals(
            ApiResult.Success(Account("Asha", 1, 1, "as***@example.com", 3)),
            result,
        )
        assertEquals("Asha", withTimeout(5_000) { name.await() })
        assertEquals("GET", server.takeRequest().method)
    }

    /**
     * A server from before the Profile screen sends neither an email address nor a number.
     *
     * @throws AssertionError if the answer is not read.
     */
    @Test
    fun `an older server sends no email and no number of expenses`() = runBlocking {
        answer(200, """{"displayName":"Asha","email":null}""")

        val result = profiles().profile()

        val account = (result as ApiResult.Success).value
        assertNull(account.email)
        assertNull(account.expenseCount)
    }

    /**
     * A new name is sent as a PATCH, and the name of the answer is passed on.
     *
     * @throws AssertionError if the request or the answer is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `PROF-1 a new name is sent and passed on`() = runBlocking {
        val repository = profiles()
        answer(200, """{"displayName":"Asha Rao"}""")
        val name = async(start = CoroutineStart.UNDISPATCHED) { repository.names.first() }

        val result = repository.rename("Asha Rao")

        assertEquals(ApiResult.Success(Account("Asha Rao")), result)
        assertEquals("Asha Rao", withTimeout(5_000) { name.await() })
        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("/api/v1/me", request.url.encodedPath)
        assertEquals("""{"displayName":"Asha Rao"}""", request.body?.utf8())
    }

    /**
     * A change that was sent is finished when its screen is gone, so that the name is still
     * passed on.
     *
     * @throws AssertionError if the name does not arrive.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `PROF-1 a name that was sent arrives after its caller is cancelled`() = runBlocking {
        val repository = profiles()
        val name = async(start = CoroutineStart.UNDISPATCHED) { repository.names.first() }
        val caller = launch(Dispatchers.IO) { repository.rename("Asha Rao") }
        // The server has the request and holds it until an answer is queued.
        server.takeRequest()
        val cancelled = launch(start = CoroutineStart.UNDISPATCHED) { caller.cancelAndJoin() }
        answer(200, """{"displayName":"Asha Rao"}""")
        cancelled.join()

        assertEquals("Asha Rao", withTimeout(5_000) { name.await() })
    }

    /**
     * The server's refusal of a name keeps its words.
     *
     * @throws AssertionError if the refusal is read as something else.
     */
    @Test
    fun `PROF-1 a refused name keeps the server's words`() = runBlocking {
        answer(
            400,
            """{"code":"INVALID_REQUEST","errors":{"displayName":"Made-up reason."}}""",
        )

        val result = profiles().rename("Asha")

        assertEquals(ApiResult.Failure(ApiFailure.InvalidName("Made-up reason.")), result)
    }

    /**
     * A request that cannot be read is no refused name.
     *
     * @throws AssertionError if it is read as one.
     */
    @Test
    fun `an unreadable request is no refused name`() = runBlocking {
        answer(400, """{"code":"INVALID_REQUEST"}""")

        val result = profiles().rename("Asha")

        assertEquals(ApiResult.Failure(ApiFailure.Other("INVALID_REQUEST")), result)
    }

    /**
     * Failures that concern the session are passed on, from each of the three calls.
     *
     * @throws AssertionError if one is missing.
     */
    @Test
    fun `AUTH-6 failures of the session are passed on`() = runBlocking {
        val repository = profiles()
        val calls: List<Pair<Int, suspend () -> Unit>> = listOf(
            401 to { repository.profile() },
            426 to { repository.rename("Asha") },
            426 to { repository.notice() },
        )

        calls.forEach { (status, call) ->
            answer(status, "")
            val failure = async(start = CoroutineStart.UNDISPATCHED) {
                repository.sessionFailures.first()
            }
            call()

            val expected = if (status == 401) {
                ApiFailure.Unauthenticated
            } else {
                ApiFailure.UpdateRequired(null)
            }
            assertEquals(expected, withTimeout(5_000) { failure.await() })
        }
    }

    /**
     * A new name that needs a newer privacy notice is passed on as a failure of the session.
     *
     * @throws AssertionError if it is not.
     */
    @Test
    fun `PRIV-2 a name that needs the notice accepted is passed on`() = runBlocking {
        val repository = profiles()
        answer(403, """{"code":"NOTICE_REQUIRED"}""")
        val failure = async(start = CoroutineStart.UNDISPATCHED) {
            repository.sessionFailures.first()
        }

        val result = repository.rename("Asha")

        assertEquals(ApiResult.Failure(ApiFailure.NoticeRequired), result)
        assertEquals(ApiFailure.NoticeRequired, withTimeout(5_000) { failure.await() })
    }

    /**
     * The notice is read for Profile.
     *
     * @throws AssertionError if it is not read.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `PROF-2 the privacy notice is read`() = runBlocking {
        answer(200, """{"version":1,"title":"Privacy","paragraphs":["One."]}""")

        val result = profiles().notice()

        assertEquals(ApiResult.Success(Notice(1, "Privacy", listOf("One."))), result)
        assertEquals("/api/v1/notice", server.takeRequest().url.encodedPath)
    }
}
