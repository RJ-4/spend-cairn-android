package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The ID of the made-up collection. */
private const val ID = "7a1d0000-0000-4000-8000-000000000001"

/** The ID of a made-up expense. */
private const val EXPENSE = "3f8e1c2a-0000-4000-8000-000000000001"

/** The server's answer with one made-up collection. */
private const val TRIP = """{"id":"$ID","name":"Made-up trip","expenseCount":13,
    "firstDate":"2026-10-12","lastDate":"2026-11-23",
    "totals":{"myExpenseAmount":"21015.00","totalPaidAmount":"34930.00",
    "pendingBackAmount":"8175.00"},"categories":[{"category":"TRAVEL","amount":"12490.00"}]}"""

/** The collection that [TRIP] describes. */
private val EXPECTED_TRIP = CollectionDetails(
    id = ID,
    name = "Made-up trip",
    expenseCount = 13,
    firstDate = LocalDate.of(2026, 10, 12),
    lastDate = LocalDate.of(2026, 11, 23),
    totals = ExpenseTotals(
        BigDecimal("21015.00"), BigDecimal("34930.00"), BigDecimal("8175.00"),
    ),
    categories = listOf(CategoryAmount(Category.TRAVEL, BigDecimal("12490.00"))),
)

/** The server's answer after a tick. */
private const val COUNT = """{"expenseCount":5,"myExpenseAmount":"4600.00"}"""

/** Tests the calls about collections against a fake server. */
class HttpCollectionRepositoryTest : FakeServerTest() {
    /** The number that both repositories raise. */
    private val changeCount = MutableStateFlow(0)
    private val collections by lazy {
        HttpCollectionRepository(client().create(CollectionApi::class.java), changeCount)
    }

    /**
     * Makes one call and gives the request that the server got.
     *
     * @param status HTTP status code of the answer.
     * @param body text of the answer.
     * @param call the call.
     * @return the request.
     * @throws InterruptedException if interrupted while reading the request.
     */
    private fun requestOf(status: Int, body: String, call: suspend () -> Any): RecordedRequest {
        answer(status, body)
        runBlocking { call() }
        return server.takeRequest()
    }

    /**
     * The list is read with its sections, and what is at its default is not sent.
     *
     * @throws AssertionError if the request or the answer is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `COL-6 the list is read with its sections and period parts`() {
        answer(
            200,
            """{"from":"2026-01-01","to":"2026-12-23","count":2,"sectioned":false,
            "expenseYears":[2026,2025],"sections":[{"year":null,"collections":[
            {"id":"$ID","name":"Made-up repair","expenseCount":6,"firstDate":"2025-12-12",
            "lastDate":"2026-08-19","myExpenseAmount":"27900.00",
            "periodMyExpenseAmount":"21400.00"},
            {"id":"b","name":"Made-up gifts","expenseCount":0,"firstDate":null,"lastDate":null,
            "myExpenseAmount":"0.00","periodMyExpenseAmount":null}]}]}""",
        )

        val result = runBlocking { collections.list() }

        val repair = CollectionRow(
            ID, "Made-up repair", 6, LocalDate.of(2025, 12, 12), LocalDate.of(2026, 8, 19),
            BigDecimal("27900.00"), BigDecimal("21400.00"),
        )
        val gifts = CollectionRow("b", "Made-up gifts", 0, myExpenseAmount = BigDecimal("0.00"))
        assertEquals(
            ApiResult.Success(
                CollectionList(
                    LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 23), 2, false,
                    listOf(2026, 2025), listOf(CollectionSection(null, listOf(repair, gifts))),
                ),
            ),
            result,
        )
        val url = server.takeRequest().url
        assertEquals("/api/v1/collections", url.encodedPath)
        assertEquals("period=ALL_TIME", url.encodedQuery)
    }

    /**
     * The period, the years back, the search and the order are sent.
     *
     * @throws AssertionError if a query is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `COL-5 the list is asked for by period, search and order`() {
        val year = requestOf(200, "{}") {
            collections.list(
                CollectionFilter(CollectionPeriod.CURRENT_YEAR, back = 1, search = "a&b"),
                ExpenseSort.AMOUNT_HIGH,
            )
        }.url
        val custom = requestOf(200, "{}") {
            collections.list(
                CollectionFilter(
                    CollectionPeriod.CUSTOM,
                    from = LocalDate.of(2026, 1, 5),
                    to = LocalDate.of(2026, 2, 6),
                ),
            )
        }.url

        assertEquals("CURRENT_YEAR", year.queryParameter("period"))
        assertEquals("1", year.queryParameter("back"))
        assertEquals("a&b", year.queryParameter("search"))
        assertEquals("AMOUNT_HIGH", year.queryParameter("sort"))
        assertEquals("period=CUSTOM&from=2026-01-05&to=2026-02-06", custom.encodedQuery)
    }

    /**
     * One collection is read, created and renamed at its addresses.
     *
     * @throws AssertionError if a request or an answer is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `COL-1 a collection is read, created and renamed`() {
        answer(200, TRIP)
        answer(201, TRIP)
        answer(200, TRIP)

        val results = runBlocking {
            listOf(
                collections.collection(ID),
                collections.create(ID, "Made-up trip"),
                collections.rename(ID, "Made-up trip"),
            )
        }

        assertEquals(List(3) { ApiResult.Success(EXPECTED_TRIP) }, results)
        val sent = List(3) { server.takeRequest() }
            .map { "${it.method} ${it.url.encodedPath} ${it.body?.utf8().orEmpty()}".trim() }
        assertEquals(
            listOf(
                "GET /api/v1/collections/$ID",
                """POST /api/v1/collections {"id":"$ID","name":"Made-up trip"}""",
                """PATCH /api/v1/collections/$ID {"name":"Made-up trip"}""",
            ),
            sent,
        )
    }

    /**
     * Deleting and ticking go to their addresses, and a tick answers the count and total.
     *
     * @throws AssertionError if a request or an answer is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `COL-11 expenses are put in and taken out, and a collection is deleted`() {
        answer(200, COUNT)
        answer(200, COUNT)
        answer(204)

        val results = runBlocking {
            listOf(
                collections.addExpense(ID, EXPENSE),
                collections.removeExpense(ID, EXPENSE),
                collections.delete(ID),
            )
        }

        val count = CollectionCount(5, BigDecimal("4600.00"))
        assertEquals(
            listOf(
                ApiResult.Success(count),
                ApiResult.Success(count),
                ApiResult.Success(Unit),
            ),
            results,
        )
        val sent = List(3) { server.takeRequest() }.map { "${it.method} ${it.url.encodedPath}" }
        assertEquals(
            listOf(
                "PUT /api/v1/collections/$ID/expenses/$EXPENSE",
                "DELETE /api/v1/collections/$ID/expenses/$EXPENSE",
                "DELETE /api/v1/collections/$ID",
            ),
            sent,
        )
    }

    /**
     * Each refusal that a screen treats differently is told apart, and none counts as a change,
     * except a taken ID.
     *
     * @throws AssertionError if a failure or the count is wrong.
     */
    @Test
    fun `COL-1 the refusals of a collection are told apart`() {
        val refusals = listOf(
            Triple(409, """{"code":"COLLECTION_NAME_USED"}""", ApiFailure.CollectionNameUsed),
            Triple(409, """{"code":"COLLECTION_LIMIT"}""", ApiFailure.CollectionLimit),
            Triple(
                400,
                """{"code":"INVALID_COLLECTION","errors":{"name":"Made-up reason"}}""",
                ApiFailure.InvalidCollection(mapOf("name" to "Made-up reason")),
            ),
        )
        for ((status, body, failure) in refusals) {
            answer(status, body)

            val result = runBlocking { collections.create(ID, "Made-up trip") }

            assertEquals(ApiResult.Failure(failure), result)
        }
        assertEquals(0, collections.changes.value)

        answer(409, """{"code":"COLLECTION_ID_CONFLICT"}""")
        assertEquals(
            ApiResult.Failure(ApiFailure.CollectionIdConflict),
            runBlocking { collections.create(ID, "Made-up trip") },
        )
        assertEquals(1, collections.changes.value)
    }

    /**
     * Every write raises the number that the expenses share, also one without an answer. Reading
     * does not.
     *
     * @throws AssertionError if the number is wrong.
     */
    @Test
    fun `COL-3 every write is counted for expenses and collections alike`() = runBlocking {
        val expenses = HttpExpenseRepository(client().create(ExpenseApi::class.java), changeCount)
        answer(200, TRIP)
        collections.collection(ID)
        answer(200, "{}")
        collections.list()
        assertEquals(0, expenses.changes.value)

        answer(201, TRIP)
        collections.create(ID, "Made-up trip")
        answer(200, TRIP)
        collections.rename(ID, "Made-up trip")
        answer(200, COUNT)
        collections.addExpense(ID, EXPENSE)
        answer(200, COUNT)
        collections.removeExpense(ID, EXPENSE)
        answer(204)
        collections.delete(ID)
        answer(500)
        collections.delete(ID)
        answer(404, """{"code":"NOT_FOUND"}""")
        collections.addExpense(ID, EXPENSE)
        // The ticks are not counted before they are announced.
        assertEquals(4, expenses.changes.value)
        collections.announceTicks()
        assertEquals(5, expenses.changes.value)

        answer(204)
        expenses.delete(EXPENSE)
        assertEquals(6, collections.changes.value)
    }

    /**
     * Any number of ticks is counted once, when it is announced, also when an outcome is unknown.
     * Refused ticks, and an announcement without ticks, count nothing.
     *
     * @throws AssertionError if the number is wrong.
     */
    @Test
    fun `COL-11 LIM-1 ticks are counted once, when announced`() = runBlocking {
        collections.announceTicks()
        answer(429, "")
        collections.addExpense(ID, EXPENSE)
        collections.announceTicks()
        assertEquals(0, collections.changes.value)

        answer(500)
        collections.addExpense(ID, EXPENSE)
        answer(200, COUNT)
        collections.removeExpense(ID, EXPENSE)
        assertEquals(0, collections.changes.value)
        collections.announceTicks()
        collections.announceTicks()

        assertEquals(1, collections.changes.value)
    }

    /**
     * A collection that is gone raises the number once, so that a list loads again but the screen
     * of the collection, which loads on each number, does not load for ever.
     *
     * @throws AssertionError if the number is wrong.
     */
    @Test
    fun `COL-3 a collection that is gone is counted once`() = runBlocking {
        repeat(3) {
            answer(404, """{"code":"NOT_FOUND"}""")

            assertEquals(ApiResult.Failure(ApiFailure.NotFound), collections.collection(ID))
        }

        assertEquals(1, collections.changes.value)
    }

    /**
     * A write that has started is finished and counted when its caller is cancelled.
     *
     * @throws AssertionError if it is not.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `COL-11 a tick is finished and counted when its caller is cancelled`() = runBlocking {
        var wentOn = false
        val caller = launch(Dispatchers.IO) {
            collections.addExpense(ID, EXPENSE)
            wentOn = true
        }
        server.takeRequest()
        caller.cancel()

        answer(200, COUNT)
        caller.join()
        collections.announceTicks()

        assertEquals(1, collections.changes.value)
        assertFalse(wentOn)
    }

    /**
     * Failures that concern the session are passed on, from a read and a write. Others stay with
     * the caller.
     *
     * @throws AssertionError if the wrong failures are passed on.
     */
    @Test
    fun `AUTH-6 failures of the session are passed on and others are not`() = runBlocking {
        val passed = mutableListOf<ApiFailure>()
        val listening = launch(Dispatchers.Unconfined) {
            collections.sessionFailures.collect { passed += it }
        }

        answer(401, "")
        collections.list()
        answer(403, """{"code":"NOTICE_REQUIRED"}""")
        collections.collection(ID)
        answer(426, """{"code":"UPDATE_REQUIRED","minimumVersion":"1.2.0"}""")
        collections.addExpense(ID, EXPENSE)
        answer(429, "")
        collections.delete(ID)
        listening.cancel()

        assertEquals(
            listOf(
                ApiFailure.Unauthenticated,
                ApiFailure.NoticeRequired,
                ApiFailure.UpdateRequired("1.2.0"),
            ),
            passed,
        )
    }
}
