package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate

/**
 * An answer of `GET /reports/summary` for December 2026 with made-up amounts, as the server writes
 * it. Its totals are not what its categories add up to, so that a test sees when the app adds up
 * instead of showing them.
 */
const val SUMMARY_JSON = """{
  "from": "2026-12-01",
  "to": "2026-12-29",
  "hasExpenses": true,
  "totals": {
    "myExpenseAmount": "52423.50",
    "totalPaidAmount": "55803.50",
    "pendingBackAmount": "2930.00"
  },
  "myExpenseCategories": [
    { "category": "OTHER_HOUSEHOLD", "amount": "20500.00" },
    { "category": "TAX_PAYMENTS", "amount": "12500.00" },
    { "category": "GROCERIES", "amount": "3564.50" },
    { "category": "INSURANCE", "amount": "1200.00" },
    { "category": "OTHER", "amount": "349.00" }
  ],
  "totalPaidCategories": [
    { "category": "OTHER_HOUSEHOLD", "amount": "20500.00" },
    { "category": "DINING", "amount": "6795.00" },
    { "category": "OTHER", "amount": "349.00" }
  ]
}"""

/**
 * The summary that [SUMMARY_JSON] describes. Change it with `copy`.
 *
 * Throws no exceptions.
 *
 * @return the summary.
 */
fun madeUpSummary() = Summary(
    from = LocalDate.of(2026, 12, 1),
    to = LocalDate.of(2026, 12, 29),
    hasExpenses = true,
    totals = ExpenseTotals(
        BigDecimal("52423.50"),
        BigDecimal("55803.50"),
        BigDecimal("2930.00"),
    ),
    myExpenseCategories = listOf(
        madeUpCategory(Category.OTHER_HOUSEHOLD, "20500.00"),
        madeUpCategory(Category.TAX_PAYMENTS, "12500.00"),
        madeUpCategory(Category.GROCERIES, "3564.50"),
        madeUpCategory(Category.INSURANCE, "1200.00"),
        madeUpCategory(Category.OTHER, "349.00"),
    ),
    totalPaidCategories = listOf(
        madeUpCategory(Category.OTHER_HOUSEHOLD, "20500.00"),
        madeUpCategory(Category.DINING, "6795.00"),
        madeUpCategory(Category.OTHER, "349.00"),
    ),
)

/**
 * A made-up total of one category, for tests.
 *
 * Throws no exceptions.
 *
 * @param category the category.
 * @param amount its total.
 * @return the pair.
 */
fun madeUpCategory(category: Category, amount: String) =
    CategoryAmount(category, BigDecimal(amount))
