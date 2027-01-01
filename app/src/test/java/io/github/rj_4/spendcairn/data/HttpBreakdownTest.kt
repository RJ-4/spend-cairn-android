package io.github.rj_4.spendcairn.data

import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Tests the call for the breakdown against a fake server. */
@OptIn(ExperimentalCoroutinesApi::class)
class HttpBreakdownTest : FakeServerTest() {
    private val expenses by lazy { HttpExpenseRepository(client().create(ExpenseApi::class.java)) }

    /**
     * Asks for a breakdown and gives the address that the server got.
     *
     * @param period which period.
     * @return the address of the request.
     * @throws InterruptedException if interrupted while reading the request.
     */
    private fun urlOf(period: ReportPeriod): HttpUrl {
        answer(200, BREAKDOWN_JSON)
        runBlocking { expenses.breakdown(period) }
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/reports/breakdown", request.url.encodedPath)
        return request.url
    }

    /**
     * The totals, amounts and percentages are read as the server wrote them, in its order.
     *
     * @throws AssertionError if something is read differently.
     */
    @Test
    fun `ANA-1 ANA-6 the breakdown is read as the server wrote it`() {
        answer(200, BREAKDOWN_JSON)

        val result = runBlocking { expenses.breakdown(ReportPeriod()) }

        assertEquals(ApiResult.Success(madeUpBreakdown()), result)
    }

    /**
     * Each period has its name in the request, and only a custom one its dates.
     *
     * @throws AssertionError if a request is wrong.
     * @throws InterruptedException if interrupted while reading a request.
     */
    @Test
    fun `ANA-1 each period is asked for in the form of the API`() {
        assertEquals("period=CURRENT_MONTH", urlOf(ReportPeriod()).query)
        assertEquals("period=LAST_YEAR", urlOf(ReportPeriod(ListPeriod.LAST_YEAR)).query)
        assertEquals(
            "period=CUSTOM&from=2026-04-01&to=2026-12-23",
            urlOf(
                ReportPeriod(
                    ListPeriod.CUSTOM,
                    LocalDate.of(2026, 4, 1),
                    LocalDate.of(2026, 12, 23),
                ),
            ).query,
        )
    }

    /**
     * A period that the server would refuse cannot be made.
     *
     * @throws AssertionError if one can.
     */
    @Test
    fun `ANA-1 only a custom period has dates`() {
        val day = LocalDate.of(2026, 12, 1)
        assertThrows(IllegalArgumentException::class.java) { ReportPeriod(ListPeriod.CUSTOM) }
        assertThrows(IllegalArgumentException::class.java) { ReportPeriod(from = day, to = day) }
    }

    /**
     * A session that is over is reported to the session, and a breakdown counts as no change.
     *
     * @throws AssertionError if it is not reported, or the change count moves.
     */
    @Test
    fun `AUTH-6 an ended session is reported and a breakdown changes nothing`() = runBlocking {
        answer(401, """{"code":"UNAUTHENTICATED"}""")
        val reported = mutableListOf<ApiFailure>()
        val collecting = launch(Dispatchers.Unconfined) { reported += expenses.sessionFailures.first() }

        val result = expenses.breakdown(ReportPeriod())
        collecting.join()

        assertEquals(ApiResult.Failure(ApiFailure.Unauthenticated), result)
        assertEquals(listOf<ApiFailure>(ApiFailure.Unauthenticated), reported)
        assertEquals(0, expenses.changes.value)
    }
}
