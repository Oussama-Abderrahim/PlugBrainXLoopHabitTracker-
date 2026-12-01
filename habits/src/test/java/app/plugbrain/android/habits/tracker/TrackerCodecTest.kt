package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.loop.LoopHabit
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TrackerCodecTest {
    private val tracker =
        Tracker(
            habits =
                listOf(
                    LoopHabit(
                        name = "📿 سبحان الله، وبحمده",
                        type = LoopHabit.Type.YES_NO,
                        position = 1,
                        color = "#1976D2",
                        question = "Said it \"100\" times, today?",
                        description = "Two\nlines",
                    ),
                    LoopHabit(
                        name = "Water",
                        type = LoopHabit.Type.NUMERICAL,
                        position = 2,
                        frequencyNumerator = 3,
                        frequencyDenominator = 7,
                        unit = "glasses",
                        targetType = LoopHabit.TargetType.AT_LEAST,
                        targetValue = 8.0,
                        isArchived = true,
                        category = "Level 2",
                    ),
                ),
            entries =
                mapOf(
                    "loop:📿 سبحان الله، وبحمده" to mapOf(20_000L to Checkmark.YES_MANUAL, 19_999L to Checkmark.NO),
                    "loop:Water" to mapOf(20_000L to 8_000),
                ),
            setups =
                mapOf(
                    "loop:📿 سبحان الله، وبحمده" to
                        HabitSetup(HabitTask.Counter("سبحان الله وبحمده", 100), rewardMinutes = 15, level = 2),
                    "habit:duha" to
                        HabitSetup(
                            HabitTask.Confirm("Pray two rak'as, \"Duha\""),
                            window = TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30)),
                            rewardMinutes = 0,
                        ),
                ),
        ).let {
            it.withHabit(
                LoopHabit(name = "Duha, renamed", type = LoopHabit.Type.YES_NO, id = "habit:duha"),
                it.setups.getValue("habit:duha"),
            )
        }

    @Test
    fun `a saved tracker reads back the same`() {
        assertEquals(tracker, TrackerCodec.decode(TrackerCodec.encode(tracker)))
    }

    @Test
    fun `a file from the first version reads, with ids from the names and no setups`() {
        val saved =
            """
            PlugBrainTracker,1
            Habit,1,الفجر 🕌,YES_NO,,,1,1,#388E3C,,,,false,
            Entry,loop:الفجر 🕌,20000,2
            """.trimIndent()

        val read = TrackerCodec.decode(saved)

        assertEquals("loop:الفجر 🕌", read.habits.single().id)
        assertEquals(Checkmark.YES_MANUAL, read.value("loop:الفجر 🕌", 20_000))
        assertEquals(emptyMap(), read.setups)
    }

    @Test
    fun `an empty tracker reads back empty`() {
        assertEquals(Tracker(), TrackerCodec.decode(TrackerCodec.encode(Tracker())))
    }

    @Test
    fun `other files are refused`() {
        assertFailsWith<IllegalArgumentException> { TrackerCodec.decode("Date,Value\n") }
    }
}
