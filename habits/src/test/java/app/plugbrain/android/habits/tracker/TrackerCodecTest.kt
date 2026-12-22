package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.loop.LoopHabit
import java.time.DayOfWeek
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
                        HabitSetup(HabitTask.Counter("سبحان الله وبحمده", 100), rewardMinutes = 15),
                    "habit:duha" to
                        HabitSetup(
                            HabitTask.Confirm("Pray two rak'as, \"Duha\""),
                            window = TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30)),
                            rewardMinutes = 0,
                            weekdays = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY),
                            isBonus = true,
                        ),
                ),
        ).let {
            it.withHabit(
                LoopHabit(name = "Duha, renamed", type = LoopHabit.Type.YES_NO, id = "habit:duha"),
                it.setups.getValue("habit:duha"),
            )
        }.withShield("habit:duha", 20_000L).withShield("habit:duha", 20_003L)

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
    fun `a setup line from before weekdays and bonus reads as every day and a must`() {
        val saved =
            """
            PlugBrainTracker,2
            Habit,1,Read,YES_NO,,,1,1,#388E3C,,,,false,,habit:read
            Setup,habit:read,CONFIRM,1,Read,,,10,0
            """.trimIndent()

        val setup = TrackerCodec.decode(saved).setup("habit:read")

        assertEquals(emptySet(), setup?.weekdays)
        assertEquals(false, setup?.isBonus)
    }

    @Test
    fun `a setup with a gate level from before reads, and the level column is written empty`() {
        val saved =
            """
            PlugBrainTracker,2
            Habit,1,Tasbih,YES_NO,,,1,1,#388E3C,,,,false,,habit:tasbih
            Setup,habit:tasbih,COUNTER,100,سبحان الله,,,15,3,1 5,BONUS
            """.trimIndent()

        val decoded = TrackerCodec.decode(saved)
        val setup = decoded.setup("habit:tasbih")

        assertEquals(HabitTask.Counter("سبحان الله", 100), setup?.task)
        assertEquals(15, setup?.rewardMinutes)
        assertEquals(true, setup?.isBonus)
        assertEquals("", TrackerCodec.encode(decoded).lines().first { it.startsWith("Setup,") }.split(",")[8])
    }

    @Test
    fun `weekdays, bonus and season are written in their own columns`() {
        val line = TrackerCodec.encode(tracker).lines().first { it.startsWith("Setup,habit:duha") }

        // No season: all year.
        assertEquals("1 5,BONUS,", line.split(",").takeLast(3).joinToString(","))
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
