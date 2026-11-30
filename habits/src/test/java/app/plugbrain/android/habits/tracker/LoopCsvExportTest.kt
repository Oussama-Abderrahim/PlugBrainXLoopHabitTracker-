package app.plugbrain.android.habits.tracker

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** Reading the zip of Loop's "Export as CSV", with made-up habits in Loop's own format. */
class LoopCsvExportTest {
    private val habitsCsv =
        """
        Position,Name,Type,Question,Description,FrequencyNumerator,FrequencyDenominator,Color,Unit,Target Type,Target Value,Archived?
        001,الفجر 🕌,YES_NO,Did you pray?,,1,1,#388E3C,,,,false
        002,"Walk, outside",YES_NO,,,3,7,#1976D2,,,,false
        003,Old,YES_NO,,,1,1,#D32F2F,,,,true
        """.trimIndent() + "\n"

    // Newest day first, a trailing empty column, as Loop writes it.
    private val checkmarksCsv =
        """
        Date,الفجر 🕌,"Walk, outside",Old,
        2026-11-29,YES_MANUAL,UNKNOWN,UNKNOWN,
        2026-11-28,NO,YES_AUTO,UNKNOWN,
        2026-11-27,SKIP,YES_MANUAL,YES_MANUAL,
        """.trimIndent() + "\n"

    private fun day(date: String) = LocalDate.parse(date).toEpochDay()

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    @Test
    fun `reads the habits and every day's check marks`() {
        val tracker = LoopCsvExport.read(zip("Habits.csv" to habitsCsv, "Checkmarks.csv" to checkmarksCsv).inputStream())

        assertEquals(listOf("الفجر 🕌", "Walk, outside", "Old"), tracker.habits.map { it.name })
        assertEquals("#388E3C", tracker.habits[0].color)
        assertEquals(Checkmark.YES_MANUAL, tracker.value("loop:الفجر 🕌", day("2026-11-29")))
        assertEquals(Checkmark.NO, tracker.value("loop:الفجر 🕌", day("2026-11-28")))
        assertEquals(Checkmark.SKIP, tracker.value("loop:الفجر 🕌", day("2026-11-27")))
        assertEquals(Checkmark.YES_AUTO, tracker.value("loop:Walk, outside", day("2026-11-28")))
        assertNull(tracker.value("loop:Walk, outside", day("2026-11-29")))
    }

    @Test
    fun `the per habit folders are ignored, the root files are enough`() {
        val tracker =
            LoopCsvExport.read(
                zip(
                    "Habits.csv" to habitsCsv,
                    "001 /Checkmarks.csv" to "Date,Value,Notes\n2026-11-01,YES_MANUAL,\n",
                    "Checkmarks.csv" to checkmarksCsv,
                ).inputStream(),
            )

        assertNull(tracker.value("loop:الفجر 🕌", day("2026-11-01")))
    }

    @Test
    fun `an export without check marks still brings the habits`() {
        val tracker = LoopCsvExport.read(zip("Habits.csv" to habitsCsv).inputStream())

        assertEquals(3, tracker.habits.size)
        assertEquals(emptyMap(), tracker.entries)
    }

    @Test
    fun `a zip without Habits_csv is not a Loop export`() {
        assertFailsWith<IllegalArgumentException> { LoopCsvExport.read(zip("notes.txt" to "hi").inputStream()) }
    }

    @Test
    fun `numerical amounts are kept as Loop stores them`() {
        assertEquals(100_000, LoopCsvExport.checkmarkValue("100000"))
        assertNull(LoopCsvExport.checkmarkValue("UNKNOWN"))
        assertNull(LoopCsvExport.checkmarkValue(""))
    }
}
