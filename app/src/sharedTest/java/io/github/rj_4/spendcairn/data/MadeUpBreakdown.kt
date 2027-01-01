package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate

/**
 * An answer of `GET /reports/breakdown` for December 2026 with made-up amounts, as the server
 * writes it. Its totals and percentages are not what its categories add up to, so that a test sees
 * when the app calculates instead of showing them.
 */
const val BREAKDOWN_JSON = """{
  "from": "2026-12-01",
  "to": "2026-12-23",
  "hasExpenses": true,
  "myExpenses": {
    "total": "52423.50",
    "categories": [
      { "category": "OTHER_HOUSEHOLD", "amount": "20500.00", "percentage": "39.1" },
      { "category": "GROCERIES", "amount": "3564.50", "percentage": "6.8" },
      { "category": "OTHER", "amount": "349.00", "percentage": "0.7" }
    ]
  },
  "totalPaid": {
    "total": "55803.50",
    "categories": [
      { "category": "DINING", "amount": "6795.00", "percentage": "100.0" }
    ]
  }
}"""

/**
 * The breakdown that [BREAKDOWN_JSON] describes. Change it with `copy`.
 *
 * Throws no exceptions.
 *
 * @return the breakdown.
 */
fun madeUpBreakdown() = Breakdown(
    from = LocalDate.of(2026, 12, 1),
    to = LocalDate.of(2026, 12, 23),
    hasExpenses = true,
    myExpenses = BreakdownTotals(
        BigDecimal("52423.50"),
        listOf(
            madeUpShare(Category.OTHER_HOUSEHOLD, "20500.00", "39.1"),
            madeUpShare(Category.GROCERIES, "3564.50", "6.8"),
            madeUpShare(Category.OTHER, "349.00", "0.7"),
        ),
    ),
    totalPaid = BreakdownTotals(
        BigDecimal("55803.50"),
        listOf(madeUpShare(Category.DINING, "6795.00", "100.0")),
    ),
)

/**
 * A made-up part of one category, for tests.
 *
 * Throws no exceptions.
 *
 * @param category the category.
 * @param amount its total.
 * @param percentage its percentage.
 * @return the part.
 */
fun madeUpShare(category: Category, amount: String, percentage: String) =
    CategoryShare(category, BigDecimal(amount), percentage)
