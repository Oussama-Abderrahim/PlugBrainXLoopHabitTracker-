package app.plugbrain.android.habits.editor

import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.ui.habits.editor.HabitForm
import app.plugbrain.android.ui.habits.editor.HowOften
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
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

    @Test
    fun `each schedule gives Loop its frequency, and set days are kept in the setup`() {
        val form = HabitForm(name = "Run", isCounter = false)
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)

        assertEquals(HabitSchedule.EVERY_DAY, form.schedule())
        assertEquals(HabitSchedule(times = 2, perDays = 7), form.copy(howOften = HowOften.WEEKLY, timesPerWeek = 2).schedule())
        assertEquals(HabitSchedule(times = 4, perDays = 30), form.copy(howOften = HowOften.MONTHLY, timesPerMonth = 4).schedule())
        assertEquals(
            HabitSchedule(times = 2, perDays = 7, weekdays = days),
            form.copy(howOften = HowOften.WEEKDAYS, weekdays = days).schedule(),
        )
        assertEquals(days, form.copy(howOften = HowOften.WEEKDAYS, weekdays = days).setup().weekdays)
        // Days picked, then another schedule chosen: they're not kept.
        assertEquals(emptySet<DayOfWeek>(), form.copy(howOften = HowOften.WEEKLY, weekdays = days).setup().weekdays)
    }

    @Test
    fun `set days need at least one day`() {
        val form = HabitForm(name = "Run", isCounter = false, howOften = HowOften.WEEKDAYS, weekdays = emptySet())

        assertTrue(form.isWeekdaysMissing)
        assertFalse(form.isValid)
    }

    @Test
    fun `a schedule and a bonus read back into the form`() {
        val weekly =
            HabitForm.of(
                duha.copy(frequencyNumerator = 3, frequencyDenominator = 7),
                HabitSetup(HabitTask.Confirm("Duha"), isBonus = true),
            )
        val days =
            HabitForm.of(
                duha.copy(frequencyNumerator = 1, frequencyDenominator = 7),
                HabitSetup(HabitTask.Confirm("Duha"), weekdays = setOf(DayOfWeek.FRIDAY)),
            )
        val loop = HabitForm.of(duha.copy(frequencyNumerator = 1, frequencyDenominator = 2), HabitSetup(HabitTask.Confirm("Duha")))

        assertEquals(HowOften.WEEKLY, weekly.howOften)
        assertEquals(3, weekly.timesPerWeek)
        assertTrue(weekly.isBonus)
        assertTrue(weekly.setup().isBonus)
        assertEquals(HowOften.WEEKDAYS, days.howOften)
        assertEquals(setOf(DayOfWeek.FRIDAY), days.weekdays)
        // A frequency the editor doesn't offer stays as it is.
        assertEquals(HowOften.LOOP, loop.howOften)
        assertEquals(HabitSchedule(times = 1, perDays = 2), loop.schedule())
    }
}
