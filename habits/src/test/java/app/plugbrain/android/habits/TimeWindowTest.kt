package app.plugbrain.android.habits

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TimeWindowTest {
    @Test
    fun aDaytimeSlotHoldsItsStartButNotItsEnd() {
        val duha = TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30))

        assertTrue(LocalTime.of(9, 0) in duha)
        assertTrue(LocalTime.of(11, 29) in duha)
        assertFalse(LocalTime.of(11, 30) in duha)
        assertFalse(LocalTime.of(8, 59) in duha)
    }

    @Test
    fun aSlotCanCrossMidnight() {
        val qiyam = TimeWindow(LocalTime.of(23, 0), LocalTime.of(5, 0))

        assertTrue(LocalTime.of(23, 30) in qiyam)
        assertTrue(LocalTime.of(2, 0) in qiyam)
        assertFalse(LocalTime.of(12, 0) in qiyam)
    }

    @Test
    fun aSlotNeedsTwoDifferentTimes() {
        assertFailsWith<IllegalArgumentException> { TimeWindow(LocalTime.NOON, LocalTime.NOON) }
    }

    @Test
    fun aSlotEndsOnItsDayOrTheMorningAfter() {
        val day = LocalDate.parse("2026-12-09").toEpochDay()

        fun at(
            date: String,
            time: String,
        ) = LocalDateTime.parse("${date}T$time").toInstant(ZoneOffset.UTC).toEpochMilli()
        val utc = ZoneOffset.UTC
        val duha = TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30))
        val qiyam = TimeWindow(LocalTime.of(23, 0), LocalTime.of(5, 0))
        val lateNight = TimeWindow(LocalTime.of(1, 0), LocalTime.of(3, 0))

        assertEquals(at("2026-12-09", "11:30"), duha.endsOn(day, zone = utc))
        assertEquals(at("2026-12-10", "05:00"), qiyam.endsOn(day, zone = utc))
        // With days from 04:00, 01:00 to 03:00 is the night after the day.
        assertEquals(at("2026-12-10", "03:00"), lateNight.endsOn(day, dayStart = LocalTime.of(4, 0), zone = utc))
        assertEquals(at("2026-12-09", "03:00"), lateNight.endsOn(day, zone = utc))
    }
}
