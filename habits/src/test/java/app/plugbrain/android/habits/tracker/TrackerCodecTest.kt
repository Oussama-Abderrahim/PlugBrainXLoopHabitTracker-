package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.loop.LoopHabit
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
        )

    @Test
    fun `a saved tracker reads back the same`() {
        assertEquals(tracker, TrackerCodec.decode(TrackerCodec.encode(tracker)))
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
