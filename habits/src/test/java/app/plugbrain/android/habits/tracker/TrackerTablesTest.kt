package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.loop.LoopHabit
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class TrackerTablesTest {
    private val pushUps = LoopHabit(name = "Push-ups", type = LoopHabit.Type.YES_NO, position = 1, category = "Body", id = "habit:p")
    private val day = LocalDate.parse("2026-12-07").toEpochDay()
    private val setup =
        HabitSetup(HabitTask.Counter("Push-ups", 20), TimeWindow(LocalTime.of(5, 0), LocalTime.of(12, 0)), rewardMinutes = 15, level = 1)
    private val tracker =
        Tracker(habits = listOf(pushUps), setups = mapOf(pushUps.id to setup))
            .withValue(pushUps.id, day, Checkmark.YES_MANUAL)
            .withValue(pushUps.id, day - 1, Checkmark.SKIP)

    @Test
    fun `habits list each habit with its setup`() {
        val lines = TrackerTables.habits(tracker, day).lines()

        assertEquals(
            "id,name,tag,color,kind,target,text,reward_minutes,from,until,level,frequency,weekdays,priority,archived,score",
            lines[0],
        )
        assertEquals(
            "habit:p,Push-ups,Body,,counter,20,Push-ups,15,05:00,12:00,1,1/1,,must,false,",
            lines[1].substringBeforeLast(",") + ",",
        )
    }

    @Test
    fun `check marks are one row each, in words`() {
        assertEquals(
            listOf("date,habit,value", "2026-12-06,habit:p,skipped", "2026-12-07,habit:p,done", ""),
            TrackerTables.checkmarks(tracker).lines(),
        )
    }

    @Test
    fun `a setup in a few words`() {
        assertEquals("counter 20, 15 min, 05:00-12:00, level 1, tag Body", TrackerTables.describe(setup, "Body"))
        assertEquals("tick, 10 min, level 0", TrackerTables.describe(HabitSetup(HabitTask.Confirm("Read"))))
        val weekdays = HabitSetup(HabitTask.Confirm("Run"), weekdays = setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY), isBonus = true)
        assertEquals("tick, 10 min, level 0, 2/7 mon wed, bonus", TrackerTables.describe(weekdays, schedule = "2/7"))
        assertEquals("tick, 10 min, level 0, 3/7", TrackerTables.describe(HabitSetup(HabitTask.Confirm("Run")), schedule = "3/7"))
    }
}
