package io.github.rj_4.spendcairn.ui.analysis

import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.Comparison
import java.time.LocalDate
import java.time.YearMonth

/** What is open on the Compare tab. */
enum class CompareChoosing {
    NOTHING,

    /** The panel of months. */
    MONTH,

    /** The panel of what the month is compared with. */
    WITH,
}

/**
 * A chosen comparison with an earlier year. It holds the month too, because the other month must
 * be the same month of the year as that one, also when the current month moves on.
 *
 * @property month the chosen month.
 * @property with the same month of an earlier year.
 */
data class YearComparison(val month: YearMonth, val with: YearMonth)

/**
 * What the Compare tab shows.
 *
 * @property today the date in India when the comparison was last asked for.
 * @property month the chosen month, or `null` for the current one, which moves on with the date.
 * @property year the chosen comparison with an earlier year, or `null` for the month before.
 * @property content what the server answered.
 * @property choosing what is open.
 */
data class CompareState(
    val today: LocalDate,
    val month: YearMonth? = null,
    val year: YearComparison? = null,
    val content: CompareContent = CompareContent.Loading,
    val choosing: CompareChoosing = CompareChoosing.NOTHING,
) {
    private val answer: Comparison?
        get() = (content as? CompareContent.Loaded)?.comparison

    /** The month that the tab is about: the server's once it answered, as on the Trend tab. */
    val shownMonth: YearMonth
        get() = answer?.month ?: year?.month ?: month ?: YearMonth.from(today)

    /**
     * The last month that can be chosen: the phone's current month, or the shown one if the server
     * is already in a later month.
     */
    val latestMonth: YearMonth
        get() = maxOf(YearMonth.from(today), shownMonth)

    /** The month it is compared with. */
    val shownWith: YearMonth
        get() = answer?.with ?: year?.with ?: shownMonth.minusMonths(1)

    /**
     * What the month can be compared with: the month before, then the earlier years that the
     * server offers, newest first. The chosen year stays, also while the answer is not there.
     */
    val choices: List<YearMonth>
        get() {
            val years = answer?.otherYears.orEmpty() + listOfNotNull(year?.with)
            return listOf(shownMonth.minusMonths(1)) + years.distinct().sortedDescending()
        }
}

/** The comparison, or why there is none to show yet. */
sealed interface CompareContent {
    /** Waiting for the answer. */
    data object Loading : CompareContent

    /**
     * The answer did not arrive.
     *
     * @property failure why it did not.
     */
    data class Failed(val failure: ApiFailure) : CompareContent

    /**
     * The server's answer.
     *
     * @property comparison both views of the two months.
     */
    data class Loaded(val comparison: Comparison) : CompareContent
}
