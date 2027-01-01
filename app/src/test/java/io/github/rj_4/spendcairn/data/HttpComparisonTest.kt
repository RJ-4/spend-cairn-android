package io.github.rj_4.spendcairn.data

import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the call for the comparison against a fake server. */
@OptIn(ExperimentalCoroutinesApi::class)
class HttpComparisonTest : FakeServerTest() {
    private val expenses by lazy { HttpExpenseRepository(client().create(ExpenseApi::class.java)) }

    /**
     * The totals, changes and percentages are read as the server wrote them, also a change below
     * 0 and a percentage that is not there.
     *
     * @throws AssertionError if something is read differently.
     */
    @Test
    fun `ANA-3 ANA-5 ANA-6 the comparison is read as the server wrote it`() {
        answer(200, COMPARISON_JSON)

        val result = runBlocking { expenses.comparison(null, null) }

        assertEquals(ApiResult.Success(shortComparison()), result)
    }

    /**
     * Without a month and another month, neither is sent, and both are sent by year and month.
     *
     * @throws AssertionError if a request is wrong.
     * @throws InterruptedException if interrupted while reading a request.
     */
    @Test
    fun `ANA-3 the months are asked for in the form of the API`() {
        answer(200, COMPARISON_JSON)
        runBlocking { expenses.comparison(null, null) }
        val current = server.takeRequest()
        assertEquals("GET", current.method)
        assertEquals("/api/v1/reports/comparison", current.url.encodedPath)
        assertEquals(null, current.url.query)

        answer(200, COMPARISON_JSON)
        runBlocking { expenses.comparison(YearMonth.of(2026, 12), YearMonth.of(2025, 12)) }
        assertEquals("month=2026-12&with=2025-12", server.takeRequest().url.query)
    }

    /**
     * A session that is over is reported to the session.
     *
     * @throws AssertionError if it is not reported.
     */
    @Test
    fun `AUTH-6 an ended session is reported`() = runBlocking {
        answer(401, """{"code":"UNAUTHENTICATED"}""")
        val reported = mutableListOf<ApiFailure>()
        val collecting = launch(Dispatchers.Unconfined) { reported += expenses.sessionFailures.first() }

        val result = expenses.comparison(null, null)
        collecting.join()

        assertEquals(ApiResult.Failure(ApiFailure.Unauthenticated), result)
        assertEquals(listOf<ApiFailure>(ApiFailure.Unauthenticated), reported)
    }

    /**
     * A change that is no amount is a failure, not a crash or a wrong number.
     *
     * @throws AssertionError if it is read.
     */
    @Test
    fun `MON-9 an unreadable change is a failure`() {
        listOf("--700.50", "+700.50", "-", "7e2").forEach {
            answer(200, COMPARISON_JSON.replace("\"-700.50\"", "\"$it\""))

            val result = runBlocking { expenses.comparison(null, null) }

            assertEquals(it, ApiResult.Failure(ApiFailure.Other(null)), result)
        }
    }
}
