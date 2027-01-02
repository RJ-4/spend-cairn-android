package io.github.rj_4.spendcairn.ui.expenseform

import io.github.rj_4.spendcairn.data.AmountInput
import io.github.rj_4.spendcairn.data.AmountProblem
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.CollectionRef
import io.github.rj_4.spendcairn.data.DateSerializer
import io.github.rj_4.spendcairn.data.Expense
import io.github.rj_4.spendcairn.data.NewExpense
import io.github.rj_4.spendcairn.data.PaymentMode
import io.github.rj_4.spendcairn.data.RepaymentStatus
import io.github.rj_4.spendcairn.data.amountToApi
import io.github.rj_4.spendcairn.data.readAmount
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** The longest description, counted in code points as the server counts (EXP-1). */
private const val LONGEST_DESCRIPTION = 200

/** The longest notes, counted the same way (EXP-3). */
private const val LONGEST_NOTES = 1000

/** The first day that the server accepts. */
private val EARLIEST_DATE: LocalDate = LocalDate.of(1900, 1, 1)

/**
 * What the form holds. Amounts are the typed texts, so that nothing the user typed is changed.
 *
 * @property id ID that the expense gets. It stays the same for every try to save it (EXP-10).
 * @property mode how it was paid.
 * @property bill the bill amount.
 * @property paid the amount paid, or `null` while it follows the bill (EXP-4).
 * @property expectedBack what is to come back. Empty means nothing.
 * @property status whether it came back. It counts only when something is expected back (MON-4).
 * @property description what it was.
 * @property date the chosen day, or `null` for today.
 * @property category what the user chose, or `null` if nothing (CAT-1).
 * @property notes further text.
 * @property expanded whether the collapsed parts are open (EXP-3).
 * @property collections the collections that are ticked, by name (COL-12).
 * @property collectionsSent whether a try to add the expense sent collections. A later try then
 *   sends them also when there are none, or the server would keep those of the earlier one.
 */
@Serializable
data class ExpenseDraft(
    val id: String,
    val mode: PaymentMode,
    val bill: String = "",
    val paid: String? = null,
    val expectedBack: String = "",
    val status: RepaymentStatus = RepaymentStatus.PENDING,
    val description: String = "",
    @Serializable(with = DateSerializer::class) val date: LocalDate? = null,
    val category: Category? = null,
    val notes: String = "",
    val expanded: Boolean = false,
    val collections: List<CollectionRef> = emptyList(),
    val collectionsSent: Boolean = false,
) {
    /** The IDs of the ticked collections. */
    val collectionIds: List<String>
        get() = collections.map { it.id }

    /** What the amount paid field shows: the bill, until the user changes it (EXP-4). */
    val paidText: String
        get() = paid ?: bill

    /**
     * Whether something is expected back, so that the repayment choice is asked (MON-4).
     *
     * Throws no exceptions.
     */
    val shared: Boolean
        get() = (expected() as? AmountInput.Valid)?.amount?.signum() == 1

    /**
     * Whether the amounts say more than the bill: another amount was paid, or something is
     * expected back. The form of a stored expense shows its amounts then. An amount that cannot
     * be read counts as another one.
     *
     * Throws no exceptions.
     */
    val amountsDiffer: Boolean
        get() {
            val billAmount = (readAmount(bill) as? AmountInput.Valid)?.amount
            val paidAmount = (readAmount(paidText) as? AmountInput.Valid)?.amount
            val samePaid = paid == null ||
                (billAmount != null && paidAmount != null && billAmount.compareTo(paidAmount) == 0)
            val back = (expected() as? AmountInput.Valid)?.amount
            return !samePaid || back == null || back.signum() != 0
        }

    /**
     * Ticks a collection, or takes the tick away (COL-12).
     *
     * Throws no exceptions.
     *
     * @param collection the collection.
     * @return the changed draft.
     */
    fun toggled(collection: CollectionRef): ExpenseDraft =
        if (collection.id in collectionIds) {
            copy(collections = collections.filter { it.id != collection.id })
        } else {
            with(collection)
        }

    /**
     * Ticks a collection.
     *
     * Throws no exceptions.
     *
     * @param collection the collection.
     * @return the draft with it, once, among the others by name.
     */
    fun with(collection: CollectionRef): ExpenseDraft = copy(
        collections = (collections.filter { it.id != collection.id } + collection)
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }),
    )

    /**
     * What the user really spends if this is saved (MON-5). It is only a preview in the form: the
     * server calculates what is stored.
     *
     * Throws no exceptions.
     *
     * @return the amount, or `null` while the amounts are not valid.
     */
    fun myExpense(): BigDecimal? {
        val amounts = listOf(Field.BILL, Field.PAID, Field.EXPECTED_BACK)
        if (problems().keys.any { it in amounts }) return null
        val paid = (readAmount(paidText) as AmountInput.Valid).amount
        val back = (expected() as AmountInput.Valid).amount
        return if (shared && status == RepaymentStatus.NOT_COMING_BACK) paid else paid - back
    }

    /**
     * Repeats the checks of the server, for quick feedback (EXP-5). The server decides.
     *
     * Throws no exceptions.
     *
     * @return what is wrong, by field. Empty if the expense can be sent.
     */
    fun problems(): Map<Field, FieldProblem> = buildMap {
        when (val input = readAmount(bill)) {
            is AmountInput.Refused -> put(
                Field.BILL,
                if (input.problem == AmountProblem.EMPTY) FieldProblem.BillMissing
                else FieldProblem.NotAllowed(input.problem),
            )
            is AmountInput.Valid ->
                if (input.amount.signum() == 0) put(Field.BILL, FieldProblem.BillZero)
        }
        // While the paid amount follows the bill, what is wrong is said about the bill. A typed one
        // can be above the bill, as with a card surcharge (MON-2).
        val typed = paid?.let { readAmount(it) }
        if (typed is AmountInput.Refused) {
            put(
                Field.PAID,
                if (typed.problem == AmountProblem.EMPTY) FieldProblem.PaidMissing
                else FieldProblem.NotAllowed(typed.problem),
            )
        }
        val paidAmount = (readAmount(paidText) as? AmountInput.Valid)?.amount
        when (val input = expected()) {
            is AmountInput.Refused ->
                put(Field.EXPECTED_BACK, FieldProblem.NotAllowed(input.problem))
            is AmountInput.Valid -> if (paidAmount != null && input.amount > paidAmount) {
                put(Field.EXPECTED_BACK, FieldProblem.ExpectedAbovePaid(paidAmount))
            }
        }
        val text = description.trim()
        if (text.isEmpty()) {
            put(Field.DESCRIPTION, FieldProblem.DescriptionMissing)
        } else if (text.codePointCount(0, text.length) > LONGEST_DESCRIPTION) {
            put(Field.DESCRIPTION, FieldProblem.DescriptionTooLong)
        }
        if (notes.codePointCount(0, notes.length) > LONGEST_NOTES) {
            put(Field.NOTES, FieldProblem.NotesTooLong)
        }
    }

    /**
     * The request that adds this expense. An edit of a stored expense takes its new values from
     * it too. Only call it when [problems] is empty.
     *
     * @param today the date in India, for a day that was not chosen.
     * @return the request. It has no category unless the draft has one (CAT-1), and no
     *   collections unless some are ticked (COL-12).
     * @throws ClassCastException if an amount is not valid.
     */
    fun toExpense(today: LocalDate): NewExpense {
        val back = (expected() as AmountInput.Valid).amount
        return NewExpense(
            id = id,
            date = date ?: today,
            description = description.trim(),
            paymentMode = mode,
            billAmount = (readAmount(bill) as AmountInput.Valid).amount,
            notes = notes.ifBlank { null },
            paidAmount = (readAmount(paidText) as AmountInput.Valid).amount,
            expectedBackAmount = back,
            repaymentStatus = status.takeIf { back.signum() > 0 },
            category = category,
            collectionIds = collectionIds.ifEmpty { null },
        )
    }

    /**
     * Reads the expected back amount, where nothing typed means 0.
     *
     * Throws no exceptions.
     *
     * @return the amount, or why it is refused.
     */
    private fun expected(): AmountInput =
        if (expectedBack.isBlank()) AmountInput.Valid(BigDecimal.ZERO) else readAmount(expectedBack)
}

/**
 * The form of a stored expense. Its amount paid is the stored one, so it does not follow the bill
 * as on a new expense (EXP-4). The parts that hold something are open (EXP-3, EXP-6).
 *
 * @return what the form shows at first.
 * @throws IllegalArgumentException if an amount is below 0.
 * @throws ArithmeticException if an amount has a part smaller than a paisa.
 */
fun Expense.toDraft(): ExpenseDraft {
    val draft = ExpenseDraft(
        id = id,
        mode = paymentMode,
        bill = billAmount.typed(),
        paid = paidAmount.typed(),
        expectedBack = if (expectedBackAmount.signum() == 0) "" else expectedBackAmount.typed(),
        status = repaymentStatus ?: RepaymentStatus.PENDING,
        description = description,
        date = date,
        category = category,
        notes = notes.orEmpty(),
        collections = collections,
    )
    return draft.copy(expanded = draft.amountsDiffer || draft.notes.isNotBlank())
}

/**
 * A stored amount as a person would have typed it, without paise when they are zero (MON-9).
 *
 * @return the text of an amount field.
 * @throws IllegalArgumentException if the amount is below 0.
 * @throws ArithmeticException if the amount has a part smaller than a paisa.
 */
private fun BigDecimal.typed(): String = amountToApi(this).removeSuffix(".00")

/**
 * Whether a day can be chosen: from 1900 to today in India, never a future one.
 *
 * Throws no exceptions.
 *
 * @param date the day.
 * @param today the date in India.
 * @return whether the server accepts it.
 */
fun canChoose(date: LocalDate, today: LocalDate): Boolean = date in EARLIEST_DATE..today

/**
 * A part of the form that a message can be about.
 *
 * @property inRequest name of the field in the request, under which the server reports it.
 * @property collapsed whether it is hidden until the form is expanded (EXP-3).
 */
enum class Field(val inRequest: String, val collapsed: Boolean = false) {
    BILL("billAmount"),
    PAID("paidAmount", collapsed = true),
    EXPECTED_BACK("expectedBackAmount", collapsed = true),
    STATUS("repaymentStatus", collapsed = true),
    DESCRIPTION("description"),
    DATE("date"),
    MODE("paymentMode"),
    CATEGORY("category", collapsed = true),
    COLLECTIONS("collectionIds", collapsed = true),
    NOTES("notes", collapsed = true),
    ;

    /**
     * What the field shows, to tell whether it changed.
     *
     * Throws no exceptions.
     *
     * @param draft what the form holds.
     * @return the value of this field.
     */
    fun valueIn(draft: ExpenseDraft): Any? = when (this) {
        BILL -> draft.bill
        PAID -> draft.paidText
        EXPECTED_BACK -> draft.expectedBack
        STATUS -> draft.status
        DESCRIPTION -> draft.description
        DATE -> draft.date
        MODE -> draft.mode
        CATEGORY -> draft.category
        COLLECTIONS -> draft.collections
        NOTES -> draft.notes
    }
}

/** What is wrong with a field, so that the screen can say it next to the field (EXP-5). */
sealed interface FieldProblem {
    /** No bill amount is typed. */
    data object BillMissing : FieldProblem

    /** The bill amount is 0. */
    data object BillZero : FieldProblem

    /** The amount paid was cleared. */
    data object PaidMissing : FieldProblem

    /**
     * The text is not an amount that an expense can have.
     *
     * @property problem why not.
     */
    data class NotAllowed(val problem: AmountProblem) : FieldProblem

    /**
     * More is expected back than was paid (MON-3).
     *
     * @property paid the amount paid.
     */
    data class ExpectedAbovePaid(val paid: BigDecimal) : FieldProblem

    /** A ticked collection was deleted meanwhile (COL-12). */
    data object CollectionsGone : FieldProblem

    /** There is no description. */
    data object DescriptionMissing : FieldProblem

    /** The description is longer than 200 characters. */
    data object DescriptionTooLong : FieldProblem

    /** The notes are longer than 1,000 characters. */
    data object NotesTooLong : FieldProblem

    /**
     * What the server said about the field.
     *
     * @property message its short message, shown as it is.
     */
    data class Server(val message: String) : FieldProblem
}
