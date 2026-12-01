package app.plugbrain.android.util

import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.habits.epochDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class DaysTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val four = LocalTime.of(4, 0)

    @Test
    fun `the next day starts at the coming local midnight`() {
        val evening = millis(LocalDateTime.of(2026, 11, 30, 22, 15))

        assertEquals(millis(LocalDateTime.of(2026, 12, 1, 0, 0)), nextDayStartMillis(evening, zone = paris))
    }

    @Test
    fun `a day that loses an hour still ends at midnight`() {
        // Clocks go forward on the night of March 29, 2026 in Paris: that day lasts 23 hours.
        val morning = millis(LocalDateTime.of(2026, 3, 29, 9, 0))

        assertEquals(millis(LocalDateTime.of(2026, 3, 30, 0, 0)), nextDayStartMillis(morning, zone = paris))
    }

    @Test
    fun `a day that starts at four began the morning before, for a time past midnight`() {
        val night = millis(LocalDateTime.of(2026, 12, 2, 1, 30))

        assertEquals(millis(LocalDateTime.of(2026, 12, 1, 4, 0)), dayStartMillis(night, four, paris))
        assertEquals(millis(LocalDateTime.of(2026, 12, 2, 4, 0)), nextDayStartMillis(night, four, paris))
    }

    @Test
    fun `a new day start applies from the day it was set for`() {
        val zone = ZoneId.systemDefault()

        fun at(time: LocalDateTime) = time.atZone(zone).toInstant().toEpochMilli()
        val firstDay = epochDay(at(LocalDateTime.of(2026, 12, 2, 12, 0)))
        val moved = DayLocked(LocalTime.MIDNIGHT).changedTo(four, today = firstDay - 1)

        // That first day starts at midnight under the old start, and only ends at four the next morning.
        assertEquals(LocalTime.MIDNIGHT, dayStartAt(moved, at(LocalDateTime.of(2026, 12, 2, 2, 0))))
        assertEquals(four, dayStartAt(moved, at(LocalDateTime.of(2026, 12, 2, 5, 0))))
        assertEquals(four, dayStartAt(moved, at(LocalDateTime.of(2026, 12, 3, 2, 0))))
    }

    private fun millis(time: LocalDateTime) = time.atZone(paris).toInstant().toEpochMilli()
}
