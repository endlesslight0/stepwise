package com.uptimeprep.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class RemindersTest {
    private val berlin = ZoneId.of("Europe/Berlin")

    @Test fun `the reminder is later today when the hour hasn't passed`() {
        val now = ZonedDateTime.of(2026, 11, 18, 9, 30, 0, 0, berlin)

        assertEquals(Duration.ofMinutes(9 * 60 + 30), Reminders.delayUntil(now, hour = 19))
    }

    @Test fun `the reminder stays at the same local hour across a daylight-saving change`() {
        // Clocks go forward at 02:00 on 29 March 2026, so that day has 23 hours.
        val now = ZonedDateTime.of(2026, 3, 28, 20, 0, 0, 0, berlin)

        val delay = Reminders.delayUntil(now, hour = 19)

        assertEquals(Duration.ofHours(22), delay)
        assertEquals(LocalTime.of(19, 0), now.plus(delay).toLocalTime())
    }
}
