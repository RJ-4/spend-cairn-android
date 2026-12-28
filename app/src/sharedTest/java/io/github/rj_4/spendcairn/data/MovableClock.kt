package io.github.rj_4.spendcairn.data

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * A clock that a test can move forward.
 *
 * @property now the current moment.
 */
class MovableClock(var now: Instant) : Clock() {
    /**
     * The zone of the clock.
     *
     * Throws no exceptions.
     *
     * @return UTC.
     */
    override fun getZone(): ZoneId = ZoneOffset.UTC

    /**
     * The same clock, as another zone sees it.
     *
     * Throws no exceptions.
     *
     * @param zone the zone.
     * @return a clock that stands at the current moment.
     */
    override fun withZone(zone: ZoneId): Clock = fixed(now, zone)

    /**
     * The current moment.
     *
     * Throws no exceptions.
     *
     * @return [now].
     */
    override fun instant() = now
}
