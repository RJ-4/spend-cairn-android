package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate

/**
 * A made-up page of the expense list for tests, of December 2026. Its totals are not the sum of its
 * expenses, as with a longer list, so that a test sees when the app adds up instead of showing them.
 *
 * Throws no exceptions.
 *
 * @param expenses the expenses of the page.
 * @param nextCursor where the next page starts, or `null` for the last one.
 * @param mine the total of "My expenses".
 * @return the page.
 */
fun madeUpPage(
    vararg expenses: Expense,
    nextCursor: String? = null,
    mine: String = "52423.50",
) = ExpensePage(
    from = LocalDate.of(2026, 12, 1),
    to = LocalDate.of(2026, 12, 23),
    totals = ExpenseTotals(BigDecimal(mine), BigDecimal("55803.50"), BigDecimal("2930.00")),
    expenses = expenses.toList(),
    nextCursor = nextCursor,
)
