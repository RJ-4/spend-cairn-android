@file:UseSerializers(AmountSerializer::class, DateSerializer::class)

package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** How an expense was paid (EXP-2), in the order the screens show. */
enum class PaymentMode {
    UPI,
    CASH,
    CREDIT_CARD,
    DEBIT_CARD,
    NETBANKING,
    WALLET_GIFT_CARD,
    PREPAID_CARD,
}

/** What an expense was for, in the order of the specification (section 4.5). */
enum class Category {
    GROCERIES,
    DINING,
    BILLS_RECHARGES,
    FUEL_TRANSPORT,
    SHOPPING,
    ENTERTAINMENT,
    HEALTH,
    INSURANCE,
    EDUCATION,
    TRAVEL,
    OTHER_HOUSEHOLD,
    TAX_PAYMENTS,
    OTHER,
}

/** Whether money that is expected back has come (MON-4). */
enum class RepaymentStatus {
    PENDING,
    RECEIVED,
    NOT_COMING_BACK,
}

/** The periods of the expense list, in the order the filter shows (LIST-1). */
enum class ListPeriod {
    CURRENT_MONTH,

    /** The whole calendar month before the current one. */
    PREVIOUS_MONTH,
    CURRENT_YEAR,

    /** The whole calendar year before the current one, which the app calls "Previous year". */
    LAST_YEAR,

    /** Every expense up to today. */
    ALL_TIME,

    /** Two dates that the user chooses, both included. */
    CUSTOM,
}

/**
 * The orders of the expense list, in the order its menu shows them (LIST-7). The server sorts.
 *
 * @property byAmount whether it sorts by the user's own share, not by date. Such a list has no
 *   days.
 */
enum class ExpenseSort(val byAmount: Boolean = false) {
    NEWEST,
    OLDEST,
    AMOUNT_HIGH(byAmount = true),
    AMOUNT_LOW(byAmount = true),
}

/**
 * A stored expense, as the server answers it. Compare its amounts with `compareTo`.
 *
 * @property id UUID that the app made when it added the expense.
 * @property date the day the expense counts on (MON-7).
 * @property description what it was.
 * @property notes further text, or `null`.
 * @property paymentMode how it was paid.
 * @property billAmount what the bill said.
 * @property paidAmount what the user paid.
 * @property expectedBackAmount what others are to give back.
 * @property repaymentStatus whether it came back, or `null` when nothing is expected.
 * @property myExpenseAmount what the user really spent. The server calculates it (MON-5).
 * @property pendingBackAmount what is still to come back. The server calculates it (MON-6).
 * @property category what it was for.
 * @property version goes up with every edit. An edit says which one it started from (EXP-7).
 * @property collections the collections that it is in, by name (COL-2).
 */
@Serializable
data class Expense(
    val id: String,
    val date: LocalDate,
    val description: String,
    val notes: String? = null,
    val paymentMode: PaymentMode,
    val billAmount: BigDecimal,
    val paidAmount: BigDecimal,
    val expectedBackAmount: BigDecimal,
    val repaymentStatus: RepaymentStatus? = null,
    val myExpenseAmount: BigDecimal,
    val pendingBackAmount: BigDecimal,
    val category: Category,
    val version: Int,
    val collections: List<CollectionRef> = emptyList(),
)

/**
 * The body that adds an expense. A value that is `null` is not sent, and the server then uses its
 * default. Amounts must have at most 2 decimals and be 0 or more, as `readAmount` gives them.
 *
 * @property id a new UUID. Sending the same one with the same values again adds nothing (EXP-10).
 * @property date the day of the expense.
 * @property description what it was, 1 to 200 characters.
 * @property paymentMode how it was paid.
 * @property billAmount what the bill said, more than 0.
 * @property notes further text, or `null`.
 * @property paidAmount what the user paid, or `null` for the whole bill.
 * @property expectedBackAmount what others are to give back, or `null` for nothing.
 * @property repaymentStatus whether it came back. Only with an expected back above 0, where `null`
 *   means pending.
 * @property category what the user chose, or `null` if the user chose none (CAT-1).
 * @property collectionIds the collections that it is in, or `null` for none (COL-12).
 */
@Serializable
data class NewExpense(
    val id: String,
    val date: LocalDate,
    val description: String,
    val paymentMode: PaymentMode,
    val billAmount: BigDecimal,
    val notes: String? = null,
    val paidAmount: BigDecimal? = null,
    val expectedBackAmount: BigDecimal? = null,
    val repaymentStatus: RepaymentStatus? = null,
    val category: Category? = null,
    val collectionIds: List<String>? = null,
)

/**
 * The body of an edit: the version it started from and only the changed fields. A field that is
 * `null` is not sent and stays as it is. [Expense.editTo] builds it.
 *
 * @property version version of the expense that the user saw (EXP-7).
 * @property date the new day.
 * @property description the new description.
 * @property notes the new notes. An empty text removes them.
 * @property paymentMode the new payment mode.
 * @property billAmount the new bill amount. It does not change the paid amount.
 * @property paidAmount the new paid amount.
 * @property expectedBackAmount the new expected back. With 0, the server removes the status.
 * @property repaymentStatus the new repayment status.
 * @property category the category that the user chose now.
 * @property collectionIds the collections that it is in afterwards. An empty list takes it out of
 *   all.
 */
@Serializable
data class ExpenseEdit(
    val version: Int,
    val date: LocalDate? = null,
    val description: String? = null,
    val notes: String? = null,
    val paymentMode: PaymentMode? = null,
    val billAmount: BigDecimal? = null,
    val paidAmount: BigDecimal? = null,
    val expectedBackAmount: BigDecimal? = null,
    val repaymentStatus: RepaymentStatus? = null,
    val category: Category? = null,
    val collectionIds: List<String>? = null,
)

/**
 * The edit that turns this expense into what a form now holds. Only what differs is in it, and
 * amounts are compared by value, so that 500 and 500.00 are the same. An unchanged category must
 * stay out, because a sent one counts as the user's choice (CAT-1).
 *
 * Throws no exceptions.
 *
 * @param values what the form holds, with the text trimmed as it is to be stored. Its `id` is not
 *   used. A `null` leaves that field as it is, so a form passes every amount it has. Notes are the
 *   exception: `null` or an empty text removes them. Collection IDs are compared as a set.
 * @return the body for the edit, from this expense's version.
 */
fun Expense.editTo(values: NewExpense): ExpenseEdit = ExpenseEdit(
    version = version,
    date = values.date.takeIf { it != date },
    description = values.description.takeIf { it != description },
    notes = values.notes.orEmpty().takeIf { it != notes.orEmpty() },
    paymentMode = values.paymentMode.takeIf { it != paymentMode },
    billAmount = values.billAmount.takeIf { it.compareTo(billAmount) != 0 },
    paidAmount = values.paidAmount?.takeIf { it.compareTo(paidAmount) != 0 },
    expectedBackAmount = values.expectedBackAmount?.takeIf { it.compareTo(expectedBackAmount) != 0 },
    repaymentStatus = values.repaymentStatus?.takeIf { it != repaymentStatus },
    category = values.category?.takeIf { it != category },
    collectionIds = values.collectionIds?.takeIf { ids ->
        ids.toSet() != collections.map { it.id }.toSet()
    },
)

/**
 * The totals of all expenses that match a filter, not only of the loaded ones (LIST-3).
 *
 * @property myExpenseAmount what the user really spent.
 * @property totalPaidAmount what the user paid.
 * @property pendingBackAmount what is still to come back.
 */
@Serializable
data class ExpenseTotals(
    val myExpenseAmount: BigDecimal,
    val totalPaidAmount: BigDecimal,
    val pendingBackAmount: BigDecimal,
)

/**
 * The total of one day of the list (LIST-5). It counts all expenses of the date that match the
 * filter, also those on other pages.
 *
 * @property date the expense date.
 * @property myExpenseAmount what the user really spent on that date.
 */
@Serializable
data class DayTotal(
    val date: LocalDate,
    val myExpenseAmount: BigDecimal,
)

/**
 * One page of the expense list, in the order that was asked for.
 *
 * @property from first day of the period.
 * @property to last day of the period.
 * @property totals totals of all matching expenses.
 * @property expenses the expenses of this page.
 * @property nextCursor where the next page starts, or `null` if this is the last one.
 * @property days the total of each date that has expenses on this page. It is empty in an order
 *   by amount. A server that does not send it leaves it empty too.
 */
@Serializable
data class ExpensePage(
    val from: LocalDate,
    val to: LocalDate,
    val totals: ExpenseTotals,
    val expenses: List<Expense>,
    val nextCursor: String? = null,
    val days: List<DayTotal> = emptyList(),
)

/**
 * Which expenses the list shows (LIST-1, LIST-2, LIST-6).
 *
 * @property period the period. The server works out its days. The list does not use
 *   [ListPeriod.PREVIOUS_MONTH] and [ListPeriod.LAST_YEAR]: it counts [back] instead.
 * @property categories any of these matches. Empty means all.
 * @property from first day, only with [ListPeriod.CUSTOM]. It must not be after [to].
 * @property to last day, only with [ListPeriod.CUSTOM].
 * @property search words that the description must hold, without spaces around them. Empty means no
 *   search. The server does the matching.
 * @property back how many months or years before the current one, only with
 *   [ListPeriod.CURRENT_MONTH] and [ListPeriod.CURRENT_YEAR].
 * @property collection ID of a collection, to list only its expenses, or `null` for all.
 * @throws IllegalArgumentException if a custom period lacks a date, another period has one, the
 *   period is one that the list does not use, or [back] counts forward or for another period.
 */
data class ExpenseFilter(
    val period: ListPeriod = ListPeriod.CURRENT_MONTH,
    val categories: Set<Category> = emptySet(),
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val search: String = "",
    val back: Int = 0,
    val collection: String? = null,
) {
    init {
        val custom = period == ListPeriod.CUSTOM
        require((from != null) == custom && (to != null) == custom) {
            "A custom period, and only that, has both dates"
        }
        require(period != ListPeriod.PREVIOUS_MONTH && period != ListPeriod.LAST_YEAR) {
            "The list counts back from the current month or year"
        }
        val counts = period == ListPeriod.CURRENT_MONTH || period == ListPeriod.CURRENT_YEAR
        require(back >= 0 && (counts || back == 0)) { "Only a month or a year counts back" }
    }
}
