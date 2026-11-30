package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.loop.LoopHabit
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
    fun `a tap cycles a day through yes, no and unknown, as in Loop`() {
        val yes = tracker.toggled(fajr.id, TODAY)
        assertEquals(Checkmark.YES_MANUAL, yes.value(fajr.id, TODAY))

        val no = yes.toggled(fajr.id, TODAY)
        assertEquals(Checkmark.NO, no.value(fajr.id, TODAY))

        assertNull(no.toggled(fajr.id, TODAY).value(fajr.id, TODAY))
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
