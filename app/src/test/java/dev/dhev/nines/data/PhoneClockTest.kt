package dev.dhev.nines.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class PhoneClockTest {
    private val before = TimeZone.getDefault()

    @After
    fun tearDown() = TimeZone.setDefault(before)

    @Test
    fun `the clock follows the phone to another time zone`() {
        listOf("Europe/Lisbon", "Asia/Tokyo").forEach { zone ->
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            assertEquals(zone, PhoneClock.zone.id)
        }
    }
}
