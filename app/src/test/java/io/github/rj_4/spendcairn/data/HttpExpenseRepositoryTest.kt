package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ID of the made-up expense. */
private const val ID = "3f8e1c2a-0000-4000-8000-000000000001"

/** The server's answer with a made-up expense: a shared dinner that is partly still owed. */
private const val DINNER = """{"id":"$ID","date":"2026-12-21","description":"Made-up dinner",
    "notes":null,"paymentMode":"CREDIT_CARD","billAmount":"3000.00","paidAmount":"3000.00",
    "expectedBackAmount":"2000.00","repaymentStatus":"PENDING","myExpenseAmount":"1000.00",
    "pendingBackAmount":"2000.00","category":"DINING","version":2}"""

/** The expense that [DINNER] describes. */
private val EXPECTED_DINNER = Expense(
    id = ID,
    date = LocalDate.of(2026, 12, 21),
    description = "Made-up dinner",
    paymentMode = PaymentMode.CREDIT_CARD,
    billAmount = BigDecimal("3000.00"),
    paidAmount = BigDecimal("3000.00"),
    expectedBackAmount = BigDecimal("2000.00"),
    repaymentStatus = RepaymentStatus.PENDING,
    myExpenseAmount = BigDecimal("1000.00"),
    pendingBackAmount = BigDecimal("2000.00"),
    category = Category.DINING,
    version = 2,
)

/**
 * The server's answer with a page of the list.
 *
 * Throws no exceptions.
 *
 * @param nextCursor the JSON of the cursor.
 * @return the body.
 */
private fun page(nextCursor: String) = """{"from":"2026-12-01","to":"2026-12-23",
    "totals":{"myExpenseAmount":"1000.00","totalPaidAmount":"3000.00",
    "pendingBackAmount":"200000000.00"},"expenses":[$DINNER],"nextCursor":$nextCursor}"""

/** A new expense with only what is required. */
private val SMALLEST = NewExpense(
    id = ID,
    date = LocalDate.of(2026, 12, 23),
    description = "Made-up auto ride",
    paymentMode = PaymentMode.UPI,
    billAmount = BigDecimal("180"),
)

/** Tests the calls about expenses against a fake server. */
@OptIn(ExperimentalCoroutinesApi::class)
class HttpExpenseRepositoryTest : FakeServerTest() {
    private val expenses by lazy { HttpExpenseRepository(client().create(ExpenseApi::class.java)) }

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
     * Makes a call that the server refuses.
     *
     * Throws no exceptions.
     *
     * @param status HTTP status code.
     * @param body text of the answer.
     * @return the failure that the app reads.
     */
    private fun refusal(status: Int, body: String): ApiFailure {
        answer(status, body)
        return (runBlocking { expenses.add(SMALLEST) } as ApiResult.Failure).failure
    }

    /**
     * Adding sends amounts as text with 2 decimals, and leaves out what was not chosen.
     *
     * @throws AssertionError if the request or the answer is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `EXP-1 adding sends the required fields only and reads the stored expense`() {
        answer(201, DINNER)

        val result = runBlocking { expenses.add(SMALLEST) }

        assertEquals(ApiResult.Success(EXPECTED_DINNER), result)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/expenses", request.url.encodedPath)
        assertEquals(
            """{"id":"$ID","date":"2026-12-23","description":"Made-up auto ride",""" +
                """"paymentMode":"UPI","billAmount":"180.00"}""",
            request.body?.utf8(),
        )
    }

    /**
     * Every optional field has the name and form of the API.
     *
     * @throws AssertionError if a field is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `MON-4 adding sends every chosen field`() {
        val full = SMALLEST.copy(
            notes = "Three of us",
            paidAmount = BigDecimal("150.5"),
            expectedBackAmount = BigDecimal("50"),
            repaymentStatus = RepaymentStatus.NOT_COMING_BACK,
            category = Category.FUEL_TRANSPORT,
        )

        val body = requestOf(200, DINNER) { expenses.add(full) }.body?.utf8()

        assertEquals(
            """{"id":"$ID","date":"2026-12-23","description":"Made-up auto ride",""" +
                """"paymentMode":"UPI","billAmount":"180.00","notes":"Three of us",""" +
                """"paidAmount":"150.50","expectedBackAmount":"50.00",""" +
                """"repaymentStatus":"NOT_COMING_BACK","category":"FUEL_TRANSPORT"}""",
            body,
        )
    }

    /**
     * The chosen collections are sent with an add and an edit, and an empty list too.
     *
     * @throws AssertionError if a body is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `COL-12 the chosen collections are sent with an expense`() {
        val added = requestOf(201, DINNER) {
            expenses.add(SMALLEST.copy(collectionIds = listOf("a", "b")))
        }.body?.utf8().orEmpty()
        val edited = requestOf(200, DINNER) {
            expenses.edit(ID, ExpenseEdit(version = 2, collectionIds = emptyList()))
        }.body?.utf8()

        assertTrue(added, added.endsWith(""","collectionIds":["a","b"]}"""))
        assertEquals("""{"version":2,"collectionIds":[]}""", edited)
    }

    /**
     * An expense names its collections.
     *
     * @throws AssertionError if they are not read.
     */
    @Test
    fun `COL-10 the collections of an expense are read`() {
        answer(200, DINNER.dropLast(1) + ""","collections":[{"id":"a","name":"Made-up trip"}]}""")

        val result = runBlocking { expenses.expense(ID) }

        assertEquals(
            ApiResult.Success(
                EXPECTED_DINNER.copy(collections = listOf(CollectionRef("a", "Made-up trip"))),
            ),
            result,
        )
    }

    /**
     * The list of one collection is asked for with its ID, also for further pages.
     *
     * @throws AssertionError if the query is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `COL-10 the list of a collection is asked for by its ID`() {
        val filter = ExpenseFilter(period = ListPeriod.ALL_TIME, collection = "a")
        var first: ApiResult<ExpensePage>? = null
        val url = requestOf(200, page("\"next\"")) {
            expenses.list(filter).also { first = it }
        }.url
        val next = requestOf(200, page("null")) {
            expenses.list(filter, (first as ApiResult.Success).value)
        }.url

        assertEquals("a", url.queryParameter("collection"))
        assertEquals("ALL_TIME", url.queryParameter("period"))
        assertEquals("a", next.queryParameter("collection"))
        assertNull(requestOf(200, page("null")) { expenses.list(ExpenseFilter()) }
            .url.queryParameter("collection"))
    }

    /**
     * An amount with a part of a paisa is never rounded on the way out.
     *
     * @throws AssertionError if it is sent.
     */
    @Test
    fun `MON-8 an amount with a third decimal is never sent`() {
        val wrong = SMALLEST.copy(billAmount = BigDecimal("1.005"))

        assertThrows(ArithmeticException::class.java) { runBlocking { expenses.add(wrong) } }
        assertEquals(0, server.requestCount)
    }

    /**
     * An amount that is a JSON number is not read, so that nothing goes through floating point.
     *
     * @throws AssertionError if it counts as an expense.
     */
    @Test
    fun `MON-8 an answer with a wrong amount or date is a failure`() {
        for (body in listOf(
            DINNER.replace("\"3000.00\"", "3000.00"),
            DINNER.replace("\"3000.00\"", "\"3e3\""),
            DINNER.replace("2026-12-21", "21/12/2026"),
        )) {
            answer(200, body)

            val result = runBlocking { expenses.expense(ID) }

            assertEquals(body, ApiResult.Failure(ApiFailure.Other(null)), result)
        }
    }

    /**
     * One expense is read from its own address.
     *
     * @throws AssertionError if the request or the answer is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `EXP-6 an expense is read by its ID`() {
        answer(200, DINNER)

        val result = runBlocking { expenses.expense(ID) }

        assertEquals(ApiResult.Success(EXPECTED_DINNER), result)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/expenses/$ID", request.url.encodedPath)
    }

    /**
     * An edit carries the version and the changed fields, also an empty text that removes notes.
     *
     * @throws AssertionError if the body is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `EXP-7 an edit sends the version and the changed fields only`() {
        val edit = ExpenseEdit(version = 2, notes = "", paidAmount = BigDecimal("0"))

        val request = requestOf(200, DINNER) { expenses.edit(ID, edit) }

        assertEquals("PATCH", request.method)
        assertEquals("/api/v1/expenses/$ID", request.url.encodedPath)
        assertEquals("""{"version":2,"notes":"","paidAmount":"0.00"}""", request.body?.utf8())
    }

    /**
     * Deleting needs no version and has no body.
     *
     * @throws AssertionError if the request or the result is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `EXP-8 deleting asks the server to delete by ID`() {
        answer(204)

        assertEquals(ApiResult.Success(Unit), runBlocking { expenses.delete(ID) })

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/api/v1/expenses/$ID", request.url.encodedPath)
    }

    /**
     * The first page asks for the period, and repeats the category parameter.
     *
     * @throws AssertionError if the query or the answer is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `LIST-2 the list is asked for by period and categories`() {
        answer(200, page(nextCursor = "null"))
        val filter = ExpenseFilter(categories = linkedSetOf(Category.DINING, Category.TRAVEL))

        val result = runBlocking { expenses.list(filter) }

        val totals = ExpenseTotals(
            BigDecimal("1000.00"),
            BigDecimal("3000.00"),
            BigDecimal("200000000.00"),
        )
        val expected = ExpensePage(
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 23),
            totals,
            listOf(EXPECTED_DINNER),
        )
        assertEquals(ApiResult.Success(expected), result)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/expenses", request.url.encodedPath)
        assertEquals("period=CURRENT_MONTH&category=DINING&category=TRAVEL", request.url.encodedQuery)
    }

    /**
     * The total of each day is read, as exact decimals.
     *
     * @throws AssertionError if a day total is lost or wrong.
     */
    @Test
    fun `LIST-5 the total of each day of a page is read`() {
        val days = """[{"date":"2026-12-23","myExpenseAmount":"123456789.50"},
            {"date":"2026-12-21","myExpenseAmount":"0.00"}]"""
        answer(200, page(nextCursor = "null").removeSuffix("}") + ""","days":$days}""")

        val result = runBlocking { expenses.list(ExpenseFilter()) }

        assertEquals(
            listOf(
                DayTotal(LocalDate.of(2026, 12, 23), BigDecimal("123456789.50")),
                DayTotal(LocalDate.of(2026, 12, 21), BigDecimal("0.00")),
            ),
            (result as ApiResult.Success).value.days,
        )
    }

    /**
     * A server from before the day totals sends none, and its answer is read as before.
     *
     * @throws AssertionError if the answer is refused or has day totals.
     */
    @Test
    fun `LIST-5 an answer without days, as of an older server, has none`() {
        answer(200, page(nextCursor = "null"))

        val result = runBlocking { expenses.list(ExpenseFilter()) }

        val read = (result as ApiResult.Success).value
        assertEquals(listOf(EXPECTED_DINNER), read.expenses)
        assertEquals(emptyList<DayTotal>(), read.days)
    }

    /**
     * A month or year is sent as the current one, with `back` for an earlier one, and "All time"
     * by its name.
     *
     * @throws AssertionError if another value is sent.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `LIST-1 the periods without dates are sent by the server's names`() {
        for ((filter, sent) in listOf(
            ExpenseFilter() to "period=CURRENT_MONTH",
            ExpenseFilter(back = 1) to "period=CURRENT_MONTH&back=1",
            ExpenseFilter(ListPeriod.CURRENT_YEAR, back = 3) to "period=CURRENT_YEAR&back=3",
            ExpenseFilter(ListPeriod.ALL_TIME) to "period=ALL_TIME",
        )) {
            val request = requestOf(500, "") { expenses.list(filter) }

            assertEquals(sent, request.url.encodedQuery)
        }
    }

    /**
     * The search is sent as it is, encoded, and left out when there is none.
     *
     * @throws AssertionError if the query is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `LIST-6 the search is sent with the list`() {
        val filter = ExpenseFilter(search = "a&b 50%")

        val request = requestOf(500, "") { expenses.list(filter) }

        assertEquals("a&b 50%", request.url.queryParameter("search"))
        assertEquals("CURRENT_MONTH", request.url.queryParameter("period"))
    }

    /**
     * A custom period sends both days.
     *
     * @throws AssertionError if the query is wrong.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `LIST-1 a custom period sends both days`() {
        val filter = ExpenseFilter(
            period = ListPeriod.CUSTOM,
            from = LocalDate.of(2026, 10, 5),
            to = LocalDate.of(2026, 11, 4),
        )

        val request = requestOf(200, page("null")) { expenses.list(filter) }

        assertEquals("period=CUSTOM&from=2026-10-05&to=2026-11-04", request.url.encodedQuery)
    }

    /**
     * Newest first is not sent, so that the request is the same as before there was a choice.
     *
     * @throws AssertionError if the query has another order, or one for newest first.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `LIST-7 each order is sent by its name, and newest first is left out`() {
        val sent = ExpenseSort.entries.map { sort ->
            requestOf(200, page("null")) { expenses.list(ExpenseFilter(), sort = sort) }
                .url.queryParameter("sort")
        }

        assertEquals(listOf(null, "OLDEST", "AMOUNT_HIGH", "AMOUNT_LOW"), sent)
    }

    /**
     * A further page is asked for in the same order as the first one.
     *
     * @throws AssertionError if the order or the cursor is missing.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `LIST-7 the next page is asked for in the same order`() {
        answer(200, page(nextCursor = "\"made-up-cursor\""))
        val first = (
            runBlocking { expenses.list(ExpenseFilter(), sort = ExpenseSort.AMOUNT_HIGH) }
                as ApiResult.Success
            ).value
        server.takeRequest()

        val request = requestOf(200, page("null")) {
            expenses.list(ExpenseFilter(), after = first, sort = ExpenseSort.AMOUNT_HIGH)
        }

        assertEquals("AMOUNT_HIGH", request.url.queryParameter("sort"))
        assertEquals("made-up-cursor", request.url.queryParameter("cursor"))
    }

    /**
     * A further page is asked for with the days of the first answer and its cursor.
     *
     * @throws AssertionError if the query moves with the day, or the last page has a next one.
     * @throws InterruptedException if interrupted while reading the request.
     */
    @Test
    fun `LIST-4 the next page keeps the days of the page before`() {
        answer(200, page(nextCursor = "\"made-up-cursor\""))
        val filter = ExpenseFilter(categories = setOf(Category.DINING))
        val first = (runBlocking { expenses.list(filter) } as ApiResult.Success).value
        server.takeRequest()

        val request = requestOf(200, page("null")) { expenses.list(filter, after = first) }

        assertEquals(
            "period=CUSTOM&from=2026-12-01&to=2026-12-23&category=DINING&cursor=made-up-cursor",
            request.url.encodedQuery,
        )
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { expenses.list(filter, after = first.copy(nextCursor = null)) }
        }
    }

    /**
     * Nothing of an expense is kept, so every look goes to the server.
     *
     * @throws AssertionError if the second call is answered from the phone.
     */
    @Test
    fun `APP-4 an expense is not kept and is asked for every time`() {
        repeat(2) { answer(200, DINNER, "Cache-Control" to "max-age=3600") }

        runBlocking { repeat(2) { expenses.expense(ID) } }

        assertEquals(2, server.requestCount)
    }

    /**
     * The messages of a refused expense arrive by field.
     *
     * @throws AssertionError if a message is lost.
     */
    @Test
    fun `EXP-5 a refused expense carries a message for each field`() {
        val body = """{"status":400,"code":"INVALID_EXPENSE","errors":{
            "billAmount":"Required.","date":"Must not be after today."}}"""

        assertEquals(
            ApiFailure.InvalidExpense(
                mapOf("billAmount" to "Required.", "date" to "Must not be after today."),
            ),
            refusal(400, body),
        )
        assertEquals(
            ApiFailure.InvalidExpense(emptyMap()),
            refusal(400, """{"code":"INVALID_EXPENSE"}"""),
        )
    }

    /**
     * The three refusals that a screen treats differently are told apart.
     *
     * @throws AssertionError if one is read as another.
     */
    @Test
    fun `EXP-7 a changed, a taken and a missing expense are told apart`() {
        assertEquals(ApiFailure.ExpenseChanged, refusal(409, """{"code":"EXPENSE_CHANGED"}"""))
        assertEquals(
            ApiFailure.ExpenseIdConflict,
            refusal(409, """{"code":"EXPENSE_ID_CONFLICT"}"""),
        )
        assertEquals(ApiFailure.NotFound, refusal(404, """{"code":"NOT_FOUND"}"""))
        assertEquals(ApiFailure.Other(null), refusal(404, "no such page"))
    }

    /**
     * The count of changes rises after each add, edit and delete, also when the answer does not
     * say what happened, and when the server says that the expenses are not what the app showed.
     * A refused write does not raise it, and neither does the list, whatever it is answered, so
     * that loading the list on each count cannot repeat for ever.
     *
     * @throws AssertionError if the count is wrong.
     */
    @Test
    fun `EXP-9 every change of the expenses is counted`() {
        /**
         * Makes a call and says how much the count rose.
         *
         * Throws no exceptions.
         *
         * @param status HTTP status code of the answer.
         * @param body text of the answer.
         * @param call the call.
         * @return how many changes were counted.
         */
        fun counted(status: Int, body: String, call: suspend () -> Any): Int {
            val before = expenses.changes.value
            answer(status, body)
            runBlocking { call() }
            return expenses.changes.value - before
        }

        assertEquals(1, counted(201, DINNER) { expenses.add(SMALLEST) })
        assertEquals(1, counted(200, DINNER) { expenses.edit(ID, ExpenseEdit(2)) })
        assertEquals(1, counted(204, "") { expenses.delete(ID) })
        assertEquals(1, counted(409, """{"code":"EXPENSE_CHANGED"}""") {
            expenses.edit(ID, ExpenseEdit(1))
        })
        assertEquals(1, counted(409, """{"code":"EXPENSE_ID_CONFLICT"}""") {
            expenses.add(SMALLEST)
        })
        assertEquals(1, counted(404, """{"code":"NOT_FOUND"}""") { expenses.expense(ID) })
        assertEquals(0, counted(200, DINNER) { expenses.expense(ID) })
        assertEquals(0, counted(200, page("null")) { expenses.list(ExpenseFilter()) })
        assertEquals(1, counted(500, "") { expenses.delete(ID) })
        assertEquals(1, counted(201, "not JSON") { expenses.add(SMALLEST) })
        assertEquals(0, counted(400, """{"code":"INVALID_EXPENSE"}""") { expenses.add(SMALLEST) })
        assertEquals(0, counted(403, """{"code":"NOTICE_REQUIRED"}""") { expenses.delete(ID) })
        assertEquals(0, counted(429, "") { expenses.edit(ID, ExpenseEdit(2)) })
        assertEquals(0, counted(404, """{"code":"NOT_FOUND"}""") { expenses.list(ExpenseFilter()) })
        assertEquals(0, counted(500, "") { expenses.list(ExpenseFilter()) })
    }

    /**
     * A write that gets no answer in time may have reached the server, so it is counted.
     *
     * @throws AssertionError if one is not counted.
     */
    @Test
    fun `EXP-9 a write without an answer is counted`() = runBlocking {
        val impatient =
            HttpExpenseRepository(client(Duration.ofMillis(500)).create(ExpenseApi::class.java))

        assertEquals(ApiResult.Failure(ApiFailure.NoConnection), impatient.add(SMALLEST))
        assertEquals(1, impatient.changes.value)
        impatient.edit(ID, ExpenseEdit(2))
        assertEquals(2, impatient.changes.value)
        impatient.delete(ID)
        assertEquals(3, impatient.changes.value)
    }

    /**
     * Leaving the screen that writes does not stop the write. It is counted once the server has
     * answered, so that a list that loads then sees it, and the caller does not go on.
     *
     * @throws AssertionError if the write is dropped, counted too early or not at all.
     */
    @Test
    fun `EXP-9 a write is finished and counted when its caller is cancelled`() = runBlocking {
        val writes = listOf<Triple<Int, String, suspend () -> Any>>(
            Triple(201, DINNER) { expenses.add(SMALLEST) },
            Triple(200, DINNER) { expenses.edit(ID, ExpenseEdit(2)) },
            Triple(204, "") { expenses.delete(ID) },
        )

        writes.forEachIndexed { before, (status, body, write) ->
            var wentOn = false
            val caller = launch(Dispatchers.IO) {
                write()
                wentOn = true
            }
            server.takeRequest()
            caller.cancel()
            assertEquals(before, expenses.changes.value)

            answer(status, body)
            caller.join()

            assertEquals(before + 1, expenses.changes.value)
            assertFalse(wentOn)
        }
    }

    /**
     * Failures that concern the session are passed on, from any call. Others stay with the caller.
     *
     * @throws AssertionError if the wrong failures are passed on.
     */
    @Test
    fun `AUTH-6 failures of the session are passed on and others are not`() = runBlocking {
        val passed = mutableListOf<ApiFailure>()
        val listening = launch(Dispatchers.Unconfined) {
            expenses.sessionFailures.collect { passed += it }
        }

        answer(401, "")
        expenses.list(ExpenseFilter())
        answer(403, """{"code":"NOTICE_REQUIRED"}""")
        expenses.add(SMALLEST)
        answer(426, """{"code":"UPDATE_REQUIRED","minimumVersion":"1.2.0"}""")
        expenses.delete(ID)
        answer(429, "")
        expenses.expense(ID)
        answer(404, """{"code":"NOT_FOUND"}""")
        expenses.edit(ID, ExpenseEdit(1))
        server.close()
        expenses.list(ExpenseFilter())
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
