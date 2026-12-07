package app.plugbrain.android.appsusage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DayUsageCalculatorTest {
    private fun started(
        pkg: String,
        at: Long,
        activity: String = "Main",
    ) = AppEvent(pkg, activity, EventType.APP_STARTED, at)

    private fun paused(
        pkg: String,
        at: Long,
        activity: String = "Main",
    ) = AppEvent(pkg, activity, EventType.APP_PAUSED, at)

    private fun screenOff(at: Long) = AppEvent("", "", EventType.SCREEN_OFF, at)

    @Test
    fun `an app opens each time it comes to the front, not between its own screens`() {
        val events =
            listOf(
                started("feed", 0),
                paused("feed", 10),
                started("feed", 11, "Detail"),
                paused("feed", 20, "Detail"),
                started("launcher", 21),
                started("feed", 30),
                screenOff(40),
                started("feed", 50),
            )

        assertEquals(mapOf("feed" to 3, "launcher" to 1), DayUsageCalculator.opens(events))
    }

    @Test
    fun `the screen counts from on to off, and from the start when it was already on`() {
        val events =
            listOf(
                DeviceEvent(DeviceEventType.SCREEN_OFF, 100),
                DeviceEvent(DeviceEventType.SCREEN_ON, 200),
                DeviceEvent(DeviceEventType.UNLOCKED, 205),
                DeviceEvent(DeviceEventType.SCREEN_OFF, 260),
                DeviceEvent(DeviceEventType.SCREEN_ON, 900),
            )

        assertEquals(100L + 60 + 100, DayUsageCalculator.screenOn(events, startTime = 0, endTime = 1_000))
    }

    @Test
    fun `a day adds up apps, opens, screen and unlocks`() {
        val usage =
            DayUsageCalculator.compute(
                appEvents = listOf(started("feed", 0), paused("feed", 600)),
                deviceEvents =
                    listOf(
                        DeviceEvent(DeviceEventType.SCREEN_ON, 0),
                        DeviceEvent(DeviceEventType.UNLOCKED, 1),
                        DeviceEvent(DeviceEventType.SCREEN_OFF, 700),
                    ),
                startTime = 0,
                endTime = 1_000,
            )

        assertEquals(DayUsage(mapOf("feed" to 600L), mapOf("feed" to 1), screenOnMillis = 700, screenOns = 1, unlocks = 1), usage)
    }

    @Test
    fun `a day Android no longer keeps is empty`() {
        assertTrue(DayUsageCalculator.compute(emptyList(), emptyList(), 0, 1_000).isEmpty)
    }
}
