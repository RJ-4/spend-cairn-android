package io.github.rj_4.spendcairn.data

import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the call for the trend against a fake server. */
@OptIn(ExperimentalCoroutinesApi::class)
class HttpTrendTest : FakeServerTest() {
    private val expenses by lazy { HttpExpenseRepository(client().create(ExpenseApi::class.java)) }

    /**
     * The days, months and totals are read as the server wrote them.
     *
     * @throws AssertionError if something is read differently.
     */
    @Test
    fun `ANA-2 ANA-6 the trend is read as the server wrote it`() {
        answer(200, TREND_JSON)

        val result = runBlocking { expenses.trend(null) }

        assertEquals(ApiResult.Success(shortTrend()), result)
    }

    /**
     * The current month is asked for without a month, and another by its year and month.
     *
     * @throws AssertionError if a request is wrong.
     * @throws InterruptedException if interrupted while reading a request.
     */
    @Test
    fun `ANA-2 a month is asked for in the form of the API`() {
        answer(200, TREND_JSON)
        runBlocking { expenses.trend(null) }
        val current = server.takeRequest()
        assertEquals("GET", current.method)
        assertEquals("/api/v1/reports/trend", current.url.encodedPath)
        assertEquals(null, current.url.query)

        answer(200, TREND_JSON)
        runBlocking { expenses.trend(YearMonth.of(2025, 3)) }
        assertEquals("month=2025-03", server.takeRequest().url.query)
    }

    /**
     * A session that is over is reported to the session, and a trend counts as no change.
     *
     * @throws AssertionError if it is not reported, or the change count moves.
     */
    @Test
    fun `AUTH-6 an ended session is reported and a trend changes nothing`() = runBlocking {
        answer(401, """{"code":"UNAUTHENTICATED"}""")
        val reported = mutableListOf<ApiFailure>()
        val collecting = launch(Dispatchers.Unconfined) { reported += expenses.sessionFailures.first() }

        val result = expenses.trend(null)
        collecting.join()

        assertEquals(ApiResult.Failure(ApiFailure.Unauthenticated), result)
        assertEquals(listOf<ApiFailure>(ApiFailure.Unauthenticated), reported)
        assertEquals(0, expenses.changes.value)
    }

    /**
     * An answer with a month that is no month is a failure, not a crash.
     *
     * @throws AssertionError if it is read.
     */
    @Test
    fun `ANA-2 an unreadable month is a failure`() {
        answer(200, TREND_JSON.replaceFirst("2026-02\"", "February\""))

        val result = runBlocking { expenses.trend(null) }

        assertEquals(ApiResult.Failure(ApiFailure.Other(null)), result)
    }
}
