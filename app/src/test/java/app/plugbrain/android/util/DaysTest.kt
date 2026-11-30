package app.plugbrain.android.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DaysTest {
    private val paris = ZoneId.of("Europe/Paris")

    @Test
    fun `the next day starts at the coming local midnight`() {
        val evening = millis(LocalDateTime.of(2026, 11, 30, 22, 15))

        assertEquals(millis(LocalDateTime.of(2026, 12, 1, 0, 0)), startOfNextDay(evening, paris))
    }

    @Test
    fun `a day that loses an hour still ends at midnight`() {
        // Clocks go forward on the night of March 29, 2026 in Paris: that day lasts 23 hours.
        val morning = millis(LocalDateTime.of(2026, 3, 29, 9, 0))

        assertEquals(millis(LocalDateTime.of(2026, 3, 30, 0, 0)), startOfNextDay(morning, paris))
    }

    private fun millis(time: LocalDateTime) = time.atZone(paris).toInstant().toEpochMilli()
}
