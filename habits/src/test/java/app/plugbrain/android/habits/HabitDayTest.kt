package app.plugbrain.android.habits

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class HabitDayTest {
    private val zone = ZoneOffset.ofHours(3)

    private fun millisAt(dateTime: LocalDateTime) = dateTime.toInstant(zone).toEpochMilli()

    @Test
    fun theDayFollowsTheLocalDateNotUtc() {
        val day = LocalDate.of(2026, 11, 29)

        assertEquals(day.toEpochDay(), epochDay(millisAt(day.atStartOfDay()), zone))
        assertEquals(day.toEpochDay(), epochDay(millisAt(day.atTime(23, 59)), zone))
        assertEquals(day.toEpochDay() + 1, epochDay(millisAt(day.plusDays(1).atStartOfDay()), zone))
    }

    @Test
    fun theTimeOfDayIsLocal() {
        val dateTime = LocalDateTime.of(2026, 11, 29, 10, 15)

        assertEquals(LocalTime.of(10, 15), timeOfDay(millisAt(dateTime), zone))
    }
}
