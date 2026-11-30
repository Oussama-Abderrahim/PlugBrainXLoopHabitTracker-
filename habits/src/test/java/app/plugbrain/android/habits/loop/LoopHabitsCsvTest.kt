package app.plugbrain.android.habits.loop

import app.plugbrain.android.habits.HabitTask
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** Reading the Habits.csv of Loop Habit Tracker's CSV export, and turning its habits into tasks. */
class LoopHabitsCsvTest {
    // As Loop writes it: quotes only around fields with a comma, a quote or a line break.
    private val csv =
        """
        Position,Name,Type,Question,Description,FrequencyNumerator,FrequencyDenominator,Color,Unit,Target Type,Target Value,Archived?,Category
        001,الفجر 🕌,YES_NO,,,1,1,#388E3C,,,,false,
        002,تسبيح,NUMERICAL,"سبحان الله، وبحمده, ""مئة"" مرة",,1,1,#00897B,مرة,AT_LEAST,100.0,false,Level 2
        003,No bread after 6 🍞,YES_NO,Did you skip bread?,,1,1,#F57C00,,,,false,
        004,Coffee,NUMERICAL,,,1,1,#795548,cups,AT_MOST,2.0,false,
        005,Old habit,YES_NO,,,3,7,#D32F2F,,,,true,
        """.trimIndent() + "\n"

    @Test
    fun readsEveryHabitRow() {
        val habits = LoopHabitsCsv.parse(csv)

        assertEquals(listOf("الفجر 🕌", "تسبيح", "No bread after 6 🍞", "Coffee", "Old habit"), habits.map { it.name })
    }

    @Test
    fun readsQuotedFieldsAndNumbers() {
        val tasbih = LoopHabitsCsv.parse(csv)[1]

        assertEquals(LoopHabit.Type.NUMERICAL, tasbih.type)
        assertEquals("سبحان الله، وبحمده, \"مئة\" مرة", tasbih.question)
        assertEquals(LoopHabit.TargetType.AT_LEAST, tasbih.targetType)
        assertEquals(100.0, tasbih.targetValue)
        assertEquals("Level 2", tasbih.category)
    }

    @Test
    fun readsFrequencyAndArchivedFlag() {
        val old = LoopHabitsCsv.parse(csv)[4]

        assertEquals(3, old.frequencyNumerator)
        assertEquals(7, old.frequencyDenominator)
        assertEquals(true, old.isArchived)
    }

    @Test
    fun readsFilesWithoutTheNewerColumns() {
        val habits = LoopHabitsCsv.parse("Position,Name,Type\r\n001,Read,YES_NO\r\n")

        assertEquals(listOf(LoopHabit(name = "Read", type = LoopHabit.Type.YES_NO, position = 1)), habits)
    }

    @Test
    fun rejectsFilesThatAreNotLoops() {
        assertFailsWith<IllegalArgumentException> { LoopHabitsCsv.parse("Date,Value\n2026-11-29,2\n") }
    }

    @Test
    fun readsNumbersWrittenInArabic() {
        assertEquals(100.0, parseNumber("١٠٠٫٠"))
        assertEquals(1500.5, parseNumber("١٬٥٠٠٫٥"))
        assertEquals(33.0, parseNumber("33,0"))
        assertNull(parseNumber(""))
    }

    @Test
    fun yesNoHabitsBecomeConfirmations() {
        val fajr = LoopHabitsCsv.parse(csv)[0].toHabit()

        assertEquals(HabitTask.Confirm("الفجر 🕌"), fajr?.task)
        assertEquals("loop:الفجر 🕌", fajr?.id)
        assertEquals(0, fajr?.level)
    }

    @Test
    fun atLeastHabitsBecomeCountersAtTheirCategoryLevel() {
        val tasbih = LoopHabitsCsv.parse(csv)[1].toHabit()

        assertEquals(100, tasbih?.task?.target)
        assertEquals(true, tasbih?.task is HabitTask.Counter)
        assertEquals(2, tasbih?.level)
    }

    @Test
    fun theQuestionIsShownWhenThereIsOne() {
        assertEquals("Did you skip bread?", LoopHabitsCsv.parse(csv)[2].toHabit()?.task?.text)
    }

    @Test
    fun limitsAndArchivedHabitsAreNotTasks() {
        val habits = LoopHabitsCsv.parse(csv)

        assertNull(habits[3].toHabit())
        assertNull(habits[4].toHabit())
    }

    @Test
    fun levelsCanBeWrittenInArabicDigits() {
        val habit = LoopHabit(name = "ورد", type = LoopHabit.Type.YES_NO, category = "مستوى ٣")

        assertEquals(3, habit.toHabit()?.level)
        assertEquals(7, habit.copy(category = "").toHabit(defaultLevel = 7)?.level)
    }

    @Test
    fun fractionalTargetsRoundUp() {
        val habit =
            LoopHabit(
                name = "Walk",
                type = LoopHabit.Type.NUMERICAL,
                targetType = LoopHabit.TargetType.AT_LEAST,
                targetValue = 2.5,
            )

        assertEquals(3, habit.toHabit()?.task?.target)
    }
}
