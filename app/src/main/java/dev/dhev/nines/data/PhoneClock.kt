package dev.dhev.nines.data

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Follows the phone's time zone. [Clock.systemDefaultZone] keeps the zone it started with. */
object PhoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()
}
