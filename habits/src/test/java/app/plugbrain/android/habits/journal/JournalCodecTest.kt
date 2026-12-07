package app.plugbrain.android.habits.journal

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class JournalCodecTest {
    private val zone = ZoneId.of("Africa/Algiers")
    private val at = OffsetDateTime.parse("2026-12-07T21:30:05+01:00").toInstant().toEpochMilli()
    private val day = LocalDate.parse("2026-12-07").toEpochDay()

    @Test
    fun `a line has the local time with its offset, the day and every column`() {
        val entry = JournalEntry(at, day, JournalEvent.TICK.code, habit = "loop:الورد الأول", value = 10, source = JournalSource.TODAY)

        assertEquals("2026-12-07T21:30:05+01:00,2026-12-07,tick,loop:الورد الأول,,10,today,\n", JournalCodec.line(entry, zone))
    }

    @Test
    fun `lines read back, with quotes and commas in the detail`() {
        val entries =
            listOf(
                JournalEntry(at, day, JournalEvent.HABIT_EDITED.code, habit = "habit:1", detail = "counter 20, 15 min, \"Body\""),
                JournalEntry(at + 1_000, day - 1, JournalEvent.APP_TIME.code, app = "com.example", value = 3_600),
            )
        val text = JournalCodec.HEADER + entries.joinToString("") { JournalCodec.line(it, zone) }

        assertEquals(entries, JournalCodec.decode(text))
    }

    @Test
    fun `the header and broken lines are skipped`() {
        val broken = "not a time,2026-12-07,tick,,,,,\n"
        val text = JournalCodec.HEADER + broken + "2026-12-07T21:30:05+01:00,2026-12-07,gate_left,,com.example,,gate,\n"

        val entries = JournalCodec.decode(text)

        assertEquals(listOf(JournalEvent.GATE_LEFT.code), entries.map { it.event })
        assertEquals(null, entries.single().value)
    }

    @Test
    fun `every event has its own code`() {
        assertEquals(JournalEvent.entries.size, JournalEvent.entries.map { it.code }.toSet().size)
        JournalEvent.entries.forEach { assertEquals(it, JournalEvent.of(it.code)) }
    }
}
