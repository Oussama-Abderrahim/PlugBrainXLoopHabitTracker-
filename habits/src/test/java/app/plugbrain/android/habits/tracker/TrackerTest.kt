package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.MyHabits
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.loop.LoopHabit
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val TODAY = 20_000L

class TrackerTest {
    private val fajr = LoopHabit(name = "الفجر 🕌", type = LoopHabit.Type.YES_NO, position = 1)
    private val wird = LoopHabit(name = "📖 الورد الأول", type = LoopHabit.Type.YES_NO, position = 2)
    private val old = LoopHabit(name = "Old", type = LoopHabit.Type.YES_NO, position = 3, isArchived = true)
    private val tracker = Tracker(habits = listOf(wird, old, fajr))

    @Test
    fun `habits not set up here are confirmations, except the presets of the four adhkar`() {
        val tasbih = LoopHabit(name = MyHabits.SubhanallahWabihamdih.name, type = LoopHabit.Type.YES_NO, position = 4)

        val habits = Tracker(listOf(fajr, tasbih)).toHabits()

        assertEquals(HabitTask.Confirm(fajr.name), habits[0].task)
        assertEquals(Habit.DEFAULT_REWARD_MINUTES, habits[0].rewardMinutes)
        assertEquals(MyHabits.SubhanallahWabihamdih, habits[1])
    }

    @Test
    fun `a habit is added at the end of the list, and edited in its place`() {
        val duha = LoopHabit(name = "Duha", type = LoopHabit.Type.YES_NO, id = "habit:duha")
        val confirm = HabitSetup(HabitTask.Confirm("Duha"), window = TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30)))

        val added = tracker.withHabit(duha, confirm)
        val edited =
            added.toggled(
                duha.id,
                TODAY,
            ).withHabit(checkNotNull(added.habit(duha.id)).copy(name = "Duha prayer"), confirm.copy(rewardMinutes = 20))

        assertEquals(listOf(fajr.id, wird.id, duha.id), edited.activeHabits.map { it.id })
        assertEquals("Duha prayer", edited.toHabits().last().name)
        assertEquals(20, edited.setup(duha.id)?.rewardMinutes)
        assertEquals(Checkmark.YES_MANUAL, edited.value(duha.id, TODAY))
    }

    @Test
    fun `a habit's schedule is its Loop frequency, or the days set here`() {
        val weekdays = setOf(DayOfWeek.FRIDAY)
        val set =
            tracker.withHabit(
                wird.copy(frequencyNumerator = 1, frequencyDenominator = 7),
                HabitSetup(HabitTask.Confirm("Read"), weekdays = weekdays),
            )

        assertEquals(HabitSchedule.EVERY_DAY, set.schedule(fajr.id))
        assertEquals(HabitSchedule(times = 1, perDays = 7, weekdays = weekdays), set.schedule(wird.id))
        assertEquals(DueState.DUE, set.due(fajr.id, TODAY)?.state)
        assertNull(set.due("loop:unknown", TODAY))
    }

    @Test
    fun `deleting a habit takes its check marks and setup with it`() {
        val counted = tracker.toggled(fajr.id, TODAY).withHabit(fajr, HabitSetup(HabitTask.Counter("الفجر", 2)))

        val deleted = counted.withoutHabit(fajr.id)

        assertEquals(listOf(wird.id), deleted.activeHabits.map { it.id })
        assertNull(deleted.value(fajr.id, TODAY))
        assertNull(deleted.setup(fajr.id))
        assertEquals(emptyMap(), deleted.setups)
    }

    @Test
    fun `an import adds Loop's new habits and check marks, and keeps what was made or edited here`() {
        val mine = LoopHabit(name = "Mine", type = LoopHabit.Type.YES_NO, id = "habit:mine")
        val here =
            tracker
                .withHabit(
                    fajr.copy(name = "Fajr", color = "#D32F2F", category = "Prayers", frequencyNumerator = 3, frequencyDenominator = 7),
                    HabitSetup(HabitTask.Confirm("Fajr"), rewardMinutes = 5),
                )
                .withHabit(mine, HabitSetup(HabitTask.Confirm("Mine")))
                .withValue(fajr.id, TODAY, Checkmark.YES_MANUAL)
                .withValue(fajr.id, TODAY - 1, Checkmark.YES_MANUAL)
        val dhuhr = LoopHabit(name = "الظهر", type = LoopHabit.Type.YES_NO, position = 1)
        val loop =
            Tracker(
                listOf(fajr.copy(color = "#388E3C"), dhuhr),
            ).withValue(fajr.id, TODAY - 1, Checkmark.NO).withValue(dhuhr.id, TODAY, Checkmark.YES_MANUAL)

        val merged = here.mergedWith(loop)

        assertEquals(listOf(fajr.id, wird.id, mine.id, dhuhr.id), merged.activeHabits.map { it.id })
        assertEquals("Fajr", merged.habit(fajr.id)?.name)
        assertEquals("#D32F2F", merged.habit(fajr.id)?.color)
        assertEquals("Prayers", merged.habit(fajr.id)?.category)
        assertEquals(5, merged.setup(fajr.id)?.rewardMinutes)
        assertEquals(HabitSchedule(times = 3, perDays = 7), merged.schedule(fajr.id))
        assertEquals(Checkmark.YES_MANUAL, merged.value(fajr.id, TODAY))
        assertEquals(Checkmark.NO, merged.value(fajr.id, TODAY - 1))
        assertEquals(Checkmark.YES_MANUAL, merged.value(dhuhr.id, TODAY))
    }

    @Test
    fun `a tap marks a day done, then not done, never skipped`() {
        val yes = tracker.toggled(fajr.id, TODAY)
        assertEquals(Checkmark.YES_MANUAL, yes.value(fajr.id, TODAY))

        assertNull(yes.toggled(fajr.id, TODAY).value(fajr.id, TODAY))
        // A skip, from a pass or from Loop, is undone by a tap that marks it done.
        assertEquals(Checkmark.YES_MANUAL, tracker.withValue(fajr.id, TODAY, Checkmark.SKIP).toggled(fajr.id, TODAY).value(fajr.id, TODAY))
    }

    @Test
    fun `a no from Loop is not done, so a tap makes it done`() {
        val no = tracker.withValue(fajr.id, TODAY, Checkmark.NO)

        assertEquals(Checkmark.YES_MANUAL, no.toggled(fajr.id, TODAY).value(fajr.id, TODAY))
    }

    @Test
    fun `an automatic yes becomes a real one when tapped`() {
        val auto = tracker.withValue(fajr.id, TODAY, Checkmark.YES_AUTO)

        assertEquals(Checkmark.YES_MANUAL, auto.toggled(fajr.id, TODAY).value(fajr.id, TODAY))
    }

    @Test
    fun `other days and habits are left as they were`() {
        val marked = tracker.withValue(fajr.id, TODAY - 1, Checkmark.YES_MANUAL).withValue(wird.id, TODAY, Checkmark.NO)

        val toggled = marked.toggled(fajr.id, TODAY)

        assertEquals(Checkmark.YES_MANUAL, toggled.value(fajr.id, TODAY - 1))
        assertEquals(Checkmark.NO, toggled.value(wird.id, TODAY))
    }

    @Test
    fun `active habits are in Loop's order, without archived ones`() {
        assertEquals(listOf(fajr, wird), tracker.activeHabits)
    }

    @Test
    fun `ids are the Loop names, like the habit gates'`() {
        assertEquals("loop:الفجر 🕌", fajr.id)
        assertEquals(fajr, tracker.habit("loop:الفجر 🕌"))
    }
}
