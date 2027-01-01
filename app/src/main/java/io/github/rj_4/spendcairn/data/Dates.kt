package io.github.rj_4.spendcairn.data

import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeParseException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** The time zone that says which day it is (spec section 3.3). */
private val INDIA = ZoneId.of("Asia/Kolkata")

/**
 * The current date in India, whatever the phone's time zone says.
 *
 * Throws no exceptions.
 *
 * @param clock gives the current moment. Tests replace it.
 * @return the date.
 */
fun todayInIndia(clock: Clock = Clock.systemUTC()): LocalDate = LocalDate.now(clock.withZone(INDIA))

/** Reads and writes a date of the API, as `yyyy-MM-dd`. */
internal object DateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)

    /**
     * Writes a date.
     *
     * Throws no exceptions.
     *
     * @param encoder where the text goes.
     * @param value the date.
     */
    override fun serialize(encoder: Encoder, value: LocalDate) =
        encoder.encodeString(value.toString())

    /**
     * Reads a date.
     *
     * @param decoder where the text comes from.
     * @return the date.
     * @throws SerializationException if the text is not a date.
     */
    override fun deserialize(decoder: Decoder): LocalDate = try {
        LocalDate.parse(decoder.decodeString())
    } catch (e: DateTimeParseException) {
        throw SerializationException("Not a date", e)
    }
}

/** Reads and writes a month of the API, as `yyyy-MM`. */
internal object MonthSerializer : KSerializer<YearMonth> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("YearMonth", PrimitiveKind.STRING)

    /**
     * Writes a month.
     *
     * Throws no exceptions.
     *
     * @param encoder where the text goes.
     * @param value the month.
     */
    override fun serialize(encoder: Encoder, value: YearMonth) =
        encoder.encodeString(value.toString())

    /**
     * Reads a month.
     *
     * @param decoder where the text comes from.
     * @return the month.
     * @throws SerializationException if the text is not a month.
     */
    override fun deserialize(decoder: Decoder): YearMonth = try {
        YearMonth.parse(decoder.decodeString())
    } catch (e: DateTimeParseException) {
        throw SerializationException("Not a month", e)
    }
}
