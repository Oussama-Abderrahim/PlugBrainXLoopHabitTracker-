package app.plugbrain.android.habits.editor

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.ui.habits.editor.HabitForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class HabitFormTest {
    private val duha =
        LoopHabit(name = "🛐 نافلة الضحى", type = LoopHabit.Type.YES_NO, color = "#F57C00", category = "Nawafil", id = "habit:duha")

    @Test
    fun `a counter needs a name, a phrase and a count from 1 to 10000`() {
        val form = HabitForm(name = "Tasbih", text = "سبحان الله", target = "100")

        assertTrue(form.isValid)
        assertFalse(form.copy(name = " ").isValid)
        assertFalse(form.copy(text = "").isValid)
        assertFalse(form.copy(target = "0").isValid)
        assertFalse(form.copy(target = "10001").isValid)
        assertFalse(form.copy(target = "").isValid)
    }

    @Test
    fun `a habit ticked once done only needs a name, and confirms its name when nothing else is said`() {
        val form = HabitForm(name = " Wird ", isCounter = false, level = 3)

        assertTrue(form.isValid)
        assertEquals(HabitSetup(HabitTask.Confirm("Wird"), level = 0), form.setup())
    }

    @Test
    fun `a time of day needs two different times`() {
        val form = HabitForm(name = "Duha", isCounter = false, isTimed = true, start = LocalTime.of(9, 0), end = LocalTime.of(9, 0))

        assertFalse(form.isValid)
        assertEquals(TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30)), form.copy(end = LocalTime.of(11, 30)).setup().window)
    }

    @Test
    fun `a habit reads back into the form it was saved from`() {
        val setup = HabitSetup(HabitTask.Counter("سبحان الله وبحمده", 33), TimeWindow(LocalTime.MIDNIGHT, LocalTime.NOON), 15, 2)

        val form = HabitForm.of(duha, setup)

        assertEquals("habit:duha", form.id)
        assertEquals("Nawafil", form.tag)
        assertEquals("#F57C00", form.color)
        assertEquals("33", form.target)
        assertEquals(setup, form.setup())
    }

    @Test
    fun `a confirmation of its own name opens with nothing to say`() {
        val form = HabitForm.of(duha, HabitSetup(HabitTask.Confirm(duha.name)))

        assertFalse(form.isCounter)
        assertEquals("", form.text)
        assertNull(form.setup().window)
    }
}
