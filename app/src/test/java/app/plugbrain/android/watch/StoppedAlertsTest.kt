package app.plugbrain.android.watch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

private val DAY = LocalDate.of(2026, 12, 9)

private fun at(
    hour: Int,
    minute: Int = 0,
    date: LocalDate = DAY,
): Long = date.atTime(hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

/** A notice that blocking stopped: at most once a morning and once an afternoon, never in the quiet hours. */
class StoppedAlertsTest {
    private val alerts = StoppedAlerts(ZoneOffset.UTC)

    @Test
    fun `it tells once in the morning and once in the afternoon`() {
        val morning = alerts.halfDayOf(at(8))

        assertTrue(alerts.shouldTell(at(8), toldIn = null, isQuiet = false))
        assertFalse(alerts.shouldTell(at(11, 59), toldIn = morning, isQuiet = false))
        assertTrue(alerts.shouldTell(at(12), toldIn = morning, isQuiet = false))
        assertFalse(alerts.shouldTell(at(22), toldIn = alerts.halfDayOf(at(12)), isQuiet = false))
        assertTrue(alerts.shouldTell(at(7, date = DAY.plusDays(1)), toldIn = alerts.halfDayOf(at(12)), isQuiet = false))
    }

    @Test
    fun `nothing in the quiet hours`() {
        assertFalse(alerts.shouldTell(at(1), toldIn = null, isQuiet = true))
    }

    @Test
    fun `it looks on its own at 9 and at 15`() {
        assertEquals(at(9), alerts.nextLook(at(3)))
        assertEquals(at(15), alerts.nextLook(at(9)))
        assertEquals(at(15), alerts.nextLook(at(12)))
        assertEquals(at(9, date = DAY.plusDays(1)), alerts.nextLook(at(15)))
    }
}
