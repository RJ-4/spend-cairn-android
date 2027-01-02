package io.github.rj_4.spendcairn.ui.home

import io.github.rj_4.spendcairn.data.SummaryPeriod
import io.github.rj_4.spendcairn.ui.expense.PeriodKind
import java.math.BigDecimal
import kotlin.math.sqrt

/**
 * How wide a category's stone is drawn, as a part of the largest one: the square root of its part
 * of the largest amount, so that small categories stay visible. It is a ratio for a drawing, and
 * never an amount, so floating point is fine.
 *
 * Throws no exceptions.
 *
 * @param amount the category's total.
 * @param largest the largest category's total.
 * @return from 0 to 1.
 */
internal fun stonePart(amount: BigDecimal, largest: BigDecimal): Float {
    if (largest.signum() <= 0) return 0f
    return sqrt(amount.toDouble() / largest.toDouble()).toFloat().coerceIn(0f, 1f)
}

/** The kind of the panel of periods that a period of Home is. Throws no exceptions. */
internal val SummaryPeriod.kind: PeriodKind
    get() = when (this) {
        SummaryPeriod.CURRENT_MONTH -> PeriodKind.MONTH
        SummaryPeriod.CURRENT_YEAR -> PeriodKind.YEAR
        SummaryPeriod.CUSTOM -> PeriodKind.CUSTOM
        SummaryPeriod.ALL_TIME -> PeriodKind.ALL_TIME
    }
