package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/**
 * A short answer of `GET /reports/comparison` with made-up amounts, as the server writes it. Its
 * totals and changes are not what its category adds up to, so that a test sees when the app
 * calculates instead of showing them.
 */
const val COMPARISON_JSON = """{
  "month": "2026-02", "with": "2026-01",
  "from": "2026-02-01", "to": "2026-02-02", "withFrom": "2026-01-01", "withTo": "2026-01-02",
  "hasEarlierData": true,
  "otherYears": ["2025-02", "2023-02"],
  "myExpenses": { "total": "999.00", "withTotal": "1500.00", "change": "-700.50",
    "percentage": "-8.4",
    "categories": [
      { "category": "DINING", "amount": "860.00", "withAmount": "0.00", "change": "860.00",
        "percentage": null } ] },
  "totalPaid": { "total": "0.00", "withTotal": "0.00", "change": "0.00", "percentage": null,
    "categories": [] }
}"""

/**
 * The comparison that [COMPARISON_JSON] describes.
 *
 * Throws no exceptions.
 *
 * @return the comparison.
 */
fun shortComparison() = Comparison(
    month = YearMonth.of(2026, 2),
    with = YearMonth.of(2026, 1),
    from = LocalDate.of(2026, 2, 1),
    to = LocalDate.of(2026, 2, 2),
    withFrom = LocalDate.of(2026, 1, 1),
    withTo = LocalDate.of(2026, 1, 2),
    hasEarlierData = true,
    otherYears = listOf(YearMonth.of(2025, 2), YearMonth.of(2023, 2)),
    myExpenses = ComparisonTotals(
        total = BigDecimal("999.00"),
        withTotal = BigDecimal("1500.00"),
        change = BigDecimal("-700.50"),
        percentage = "-8.4",
        categories = listOf(
            madeUpChange(Category.DINING, "860.00", "0.00", "860.00", null),
        ),
    ),
    totalPaid = madeUpComparisonTotals("0.00", "0.00", "0.00", null, emptyList()),
)

/**
 * One category's change, for tests.
 *
 * Throws no exceptions.
 *
 * @param category the category.
 * @param amount the chosen month's amount.
 * @param withAmount the other month's amount.
 * @param change the change.
 * @param percentage the percentage, or `null`.
 * @return the change.
 */
fun madeUpChange(
    category: Category,
    amount: String,
    withAmount: String,
    change: String,
    percentage: String?,
) = CategoryChange(
    category,
    BigDecimal(amount),
    BigDecimal(withAmount),
    BigDecimal(change),
    percentage,
)

/**
 * One view of a comparison, for tests.
 *
 * Throws no exceptions.
 *
 * @param total the chosen month's total.
 * @param withTotal the other month's total.
 * @param change the change.
 * @param percentage the percentage, or `null`.
 * @param categories the categories.
 * @return the view.
 */
fun madeUpComparisonTotals(
    total: String,
    withTotal: String,
    change: String,
    percentage: String?,
    categories: List<CategoryChange>,
) = ComparisonTotals(
    BigDecimal(total),
    BigDecimal(withTotal),
    BigDecimal(change),
    percentage,
    categories,
)

/**
 * December 2026 up to the 23rd compared with November, with the made-up amounts of the design.
 * "Total paid" is another made-up view. Change it with `copy`.
 *
 * Throws no exceptions.
 *
 * @return the comparison.
 */
fun madeUpComparison() = Comparison(
    month = YearMonth.of(2026, 12),
    with = YearMonth.of(2026, 11),
    from = LocalDate.of(2026, 12, 1),
    to = LocalDate.of(2026, 12, 23),
    withFrom = LocalDate.of(2026, 11, 1),
    withTo = LocalDate.of(2026, 11, 23),
    hasEarlierData = true,
    otherYears = listOf(YearMonth.of(2025, 12)),
    myExpenses = madeUpComparisonTotals(
        "52423.50",
        "38190.00",
        "14233.50",
        "37.3",
        listOf(
            madeUpChange(Category.OTHER_HOUSEHOLD, "20500", "20500", "0", "0.0"),
            madeUpChange(Category.TAX_PAYMENTS, "12500", "0", "12500", null),
            madeUpChange(Category.GROCERIES, "3564.50", "3890", "-325.50", "-8.4"),
            madeUpChange(Category.DINING, "3415", "2740", "675", "24.6"),
            madeUpChange(Category.BILLS_RECHARGES, "3370", "3120", "250", "8.0"),
            madeUpChange(Category.FUEL_TRANSPORT, "2860", "2210", "650", "29.4"),
            madeUpChange(Category.SHOPPING, "2700", "4650", "-1950", "-41.9"),
            madeUpChange(Category.HEALTH, "2235", "480", "1755", "365.6"),
            madeUpChange(Category.TRAVEL, "930", "0", "930", null),
            madeUpChange(Category.OTHER, "349", "0", "349", null),
            madeUpChange(Category.ENTERTAINMENT, "0", "600", "-600", "-100.0"),
        ),
    ),
    totalPaid = madeUpComparisonTotals(
        "55803.50",
        "40000.00",
        "15803.50",
        "39.5",
        listOf(madeUpChange(Category.DINING, "3515", "2800", "715", "25.5")),
    ),
)
