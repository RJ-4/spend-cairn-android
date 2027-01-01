package io.github.rj_4.spendcairn.data

import java.math.BigDecimal
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** The largest amount of one expense (MON-8). A total can be higher. */
private val LARGEST_EXPENSE = BigDecimal("100000000")

/**
 * What a person may type: digits and commas for the rupees, then maybe a point and the paise. It
 * says `[0-9]`, because on Android `\d` also matches the digits of other scripts.
 */
private val TYPED_AMOUNT = Regex("""[0-9][0-9,]*(?:\.([0-9]+))?""")

/** An amount as the API writes it: digits with at most 2 decimals. */
private val API_AMOUNT = Regex("""[0-9]+(?:\.[0-9]{1,2})?""")

/** An amount that is being typed without commas: digits, and maybe a point and more. */
private val UNGROUPED = Regex("""[0-9]+(?:\.[0-9]*)?""")

/** What came of reading the text of an amount field. */
sealed interface AmountInput {
    /**
     * The text is an amount.
     *
     * @property amount the amount in rupees. It can be 0.
     */
    data class Valid(val amount: BigDecimal) : AmountInput

    /**
     * The text is not an amount that an expense can have.
     *
     * @property problem why not.
     */
    data class Refused(val problem: AmountProblem) : AmountInput
}

/** Why a text is refused as an amount, so that a screen can say it next to the field. */
enum class AmountProblem {
    /** There is nothing but spaces. */
    EMPTY,

    /** The text is something else than an amount, such as words or a negative number. */
    NOT_AN_AMOUNT,

    /** There are more than 2 decimals. */
    TOO_MANY_DECIMALS,

    /** The amount is above ₹10,00,00,000. */
    TOO_LARGE,
}

/**
 * Reads what a person typed or pasted into an amount field. Spaces around it, a rupee sign in front
 * of it and commas among the rupees are accepted. Everything else is refused.
 *
 * Throws no exceptions.
 *
 * @param text the text of the field.
 * @return the amount, or why there is none. Whether 0 is allowed is for the form to say.
 */
fun readAmount(text: String): AmountInput {
    // isSpaceChar adds the no-break space, which text copied from a page can have.
    val trimmed = text.trim { it.isWhitespace() || Character.isSpaceChar(it) }
    if (trimmed.isEmpty()) return AmountInput.Refused(AmountProblem.EMPTY)
    val number = trimmed.removePrefix("₹")
    val match = TYPED_AMOUNT.matchEntire(number)
        ?: return AmountInput.Refused(AmountProblem.NOT_AN_AMOUNT)
    if (match.groupValues[1].length > 2) {
        return AmountInput.Refused(AmountProblem.TOO_MANY_DECIMALS)
    }
    val amount = BigDecimal(number.replace(",", ""))
    if (amount > LARGEST_EXPENSE) return AmountInput.Refused(AmountProblem.TOO_LARGE)
    return AmountInput.Valid(amount)
}

/**
 * Writes an amount for showing, with the rupee sign and Indian digit grouping, such as ₹1,23,456.50
 * (MON-9). Paise are left out when they are zero. It never rounds, and it has no upper limit,
 * because a total can be far above the limit of one expense. It works on the decimal's own text,
 * because a locale's formatter can differ between the PC and a phone.
 *
 * @param amount the amount in rupees, 0 or more.
 * @return the text to show.
 * @throws IllegalArgumentException if the amount is below 0.
 * @throws ArithmeticException if the amount has a part smaller than a paisa.
 */
fun formatAmount(amount: BigDecimal): String {
    val (rupees, paise) = amountToApi(amount).split('.')
    val shownPaise = if (paise == "00") "" else ".$paise"
    return "₹${groupDigits(rupees)}$shownPaise"
}

/**
 * Writes an amount as the API takes it: plain digits with 2 decimals, such as `500.50`, never with
 * an exponent.
 *
 * @param amount the amount in rupees, 0 or more.
 * @return the text for a request.
 * @throws IllegalArgumentException if the amount is below 0.
 * @throws ArithmeticException if the amount has a part smaller than a paisa.
 */
fun amountToApi(amount: BigDecimal): String {
    require(amount.signum() >= 0) { "An amount is never below 0" }
    // Without a rounding mode, setScale fails instead of rounding.
    return amount.setScale(2).toPlainString()
}

/**
 * Reads an amount of an answer of the server.
 *
 * Throws no exceptions.
 *
 * @param text the text in the answer.
 * @return the amount in rupees, or `null` if the text is not digits with at most 2 decimals.
 */
fun amountFromApi(text: String): BigDecimal? =
    if (API_AMOUNT.matches(text)) BigDecimal(text) else null

/**
 * Reads and writes a change between two amounts (ANA-5), which is an amount with a `-` in front if
 * it went down.
 */
internal object SignedAmountSerializer : KSerializer<BigDecimal> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("SignedAmount", PrimitiveKind.STRING)

    /**
     * Writes a change.
     *
     * @param encoder where the text goes.
     * @param value the change in rupees.
     * @throws ArithmeticException if it has a part smaller than a paisa.
     */
    override fun serialize(encoder: Encoder, value: BigDecimal) =
        encoder.encodeString(value.setScale(2).toPlainString())

    /**
     * Reads a change with [amountFromApi], which it may have a `-` in front of.
     *
     * @param decoder where the text comes from.
     * @return the change in rupees.
     * @throws SerializationException if the value is not a change as text.
     */
    override fun deserialize(decoder: Decoder): BigDecimal {
        val text = decoder.decodeString()
        val amount = amountFromApi(text.removePrefix("-"))
            ?: throw SerializationException("Not an amount")
        return if (text.startsWith("-")) amount.negate() else amount
    }
}

/** Reads and writes an amount of the API, which is text and never a JSON number. */
internal object AmountSerializer : KSerializer<BigDecimal> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Amount", PrimitiveKind.STRING)

    /**
     * Writes an amount with [amountToApi].
     *
     * @param encoder where the text goes.
     * @param value the amount in rupees, 0 or more.
     * @throws IllegalArgumentException if the amount is below 0.
     * @throws ArithmeticException if the amount has a part smaller than a paisa.
     */
    override fun serialize(encoder: Encoder, value: BigDecimal) =
        encoder.encodeString(amountToApi(value))

    /**
     * Reads an amount with [amountFromApi].
     *
     * @param decoder where the text comes from.
     * @return the amount in rupees.
     * @throws SerializationException if the value is not an amount as text.
     */
    override fun deserialize(decoder: Decoder): BigDecimal =
        amountFromApi(decoder.decodeString()) ?: throw SerializationException("Not an amount")
}

/**
 * Puts the commas of Indian grouping into an amount while it is typed (MON-9). A text with commas
 * of its own, or with anything else than digits and a point, stays as it is.
 *
 * Throws no exceptions.
 *
 * @param typed the text of the field.
 * @return the text with commas among the rupees. It only adds commas.
 */
fun groupTyped(typed: String): String {
    if (!UNGROUPED.matches(typed)) return typed
    val rupees = typed.substringBefore('.')
    return groupDigits(rupees) + typed.removePrefix(rupees)
}

/**
 * Puts the commas of Indian grouping into the rupees: one before the last three digits, and one
 * before every two further to the left.
 *
 * Throws no exceptions.
 *
 * @param rupees digits only.
 * @return the digits with commas.
 */
private fun groupDigits(rupees: String): String {
    val beforeLastThree = rupees.dropLast(3)
    if (beforeLastThree.isEmpty()) return rupees
    val pairs = beforeLastThree.reversed().chunked(2).joinToString(",").reversed()
    return "$pairs,${rupees.takeLast(3)}"
}
