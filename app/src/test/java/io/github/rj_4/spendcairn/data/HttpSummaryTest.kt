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

/** Tests the call for the home screen's summary against a fake server. */
@OptIn(ExperimentalCoroutinesApi::class)
class HttpSummaryTest : FakeServerTest() {
    private val expenses by lazy { HttpExpenseRepository(client().create(ExpenseApi::class.java)) }

    /**
     * Asks for a summary and gives the address that the server got.
     *
     * @param filter which period.
     * @return the address of the request.
     * @throws InterruptedException if interrupted while reading the request.
     */
    private fun urlOf(filter: SummaryFilter): HttpUrl {
        answer(200, SUMMARY_JSON)
        runBlocking { expenses.summary(filter) }
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/reports/summary", request.url.encodedPath)
        return request.url
    }

    /**
     * The answer's totals, days and categories are read as the server wrote them, in its order.
     *
     * @throws AssertionError if something is read differently.
     */
    @Test
    fun `HOME-2 HOME-4 the summary is read as the server wrote it`() {
        answer(200, SUMMARY_JSON)

        val result = runBlocking { expenses.summary(SummaryFilter()) }

        assertEquals(ApiResult.Success(madeUpSummary()), result)
    }

    /**
     * Each period has its name in the request. The current one is asked for without `back` and
     * dates, an earlier one with `back`, and a custom one with its dates.
     *
     * @throws AssertionError if a request is wrong.
     * @throws InterruptedException if interrupted while reading a request.
     */
    @Test
    fun `HOME-1 each period is asked for in the form of the API`() {
        assertEquals("period=CURRENT_MONTH", urlOf(SummaryFilter()).query)
        assertEquals("period=WEEK", urlOf(SummaryFilter(SummaryPeriod.WEEK)).query)
        assertEquals("period=ALL_TIME", urlOf(SummaryFilter(SummaryPeriod.ALL_TIME)).query)
        assertEquals(
            "period=CURRENT_MONTH&back=1",
            urlOf(SummaryFilter(back = 1)).query,
        )
        assertEquals(
            "period=CURRENT_YEAR&back=3",
            urlOf(SummaryFilter(SummaryPeriod.CURRENT_YEAR, back = 3)).query,
        )
        assertEquals(
            "period=CUSTOM&from=2026-04-01&to=2026-12-23",
            urlOf(
                SummaryFilter(
                    SummaryPeriod.CUSTOM,
                    from = LocalDate.of(2026, 4, 1),
                    to = LocalDate.of(2026, 12, 23),
                ),
            ).query,
        )
    }

    /**
     * A filter that the server would refuse cannot be made.
     *
     * @throws AssertionError if one can.
     */
    @Test
    fun `HOME-1 only a custom period has dates and only a week, month or year counts back`() {
        val day = LocalDate.of(2026, 12, 1)
        assertThrows(IllegalArgumentException::class.java) { SummaryFilter(SummaryPeriod.CUSTOM) }
        assertThrows(IllegalArgumentException::class.java) { SummaryFilter(from = day, to = day) }
        assertThrows(IllegalArgumentException::class.java) { SummaryFilter(back = -1) }
        assertThrows(IllegalArgumentException::class.java) {
            SummaryFilter(SummaryPeriod.ALL_TIME, back = 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SummaryFilter(SummaryPeriod.CUSTOM, back = 1, from = day, to = day)
        }
    }

    /**
     * A session that is over is reported to the session, and a summary counts as no change.
     *
     * @throws AssertionError if it is not reported, or the change count moves.
     */
    @Test
    fun `AUTH-6 an ended session is reported and a summary changes nothing`() = runBlocking {
        answer(401, """{"code":"UNAUTHENTICATED"}""")
        val reported = mutableListOf<ApiFailure>()
        val collecting = launch(Dispatchers.Unconfined) { reported += expenses.sessionFailures.first() }

        val result = expenses.summary(SummaryFilter())
        collecting.join()

        assertEquals(ApiResult.Failure(ApiFailure.Unauthenticated), result)
        assertEquals(listOf<ApiFailure>(ApiFailure.Unauthenticated), reported)
        assertEquals(0, expenses.changes.value)
    }
}
