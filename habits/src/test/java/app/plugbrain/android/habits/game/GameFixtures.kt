package app.plugbrain.android.habits.game

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import java.time.LocalDate

// A Wednesday.
internal val TODAY = LocalDate.parse("2026-12-09").toEpochDay()

internal fun yesNo(
    name: String,
    category: String = "",
    times: Int = 1,
    perDays: Int = 1,
) = LoopHabit(
    name = name,
    type = LoopHabit.Type.YES_NO,
    category = category,
    color = "#388E3C",
    frequencyNumerator = times,
    frequencyDenominator = perDays,
)

/** [tracker] with [habit] done on each of [days]. */
internal fun Tracker.done(
    habit: LoopHabit,
    days: Iterable<Long>,
): Tracker = days.fold(this) { tracker, day -> tracker.withValue(habit.id, day, Checkmark.YES_MANUAL) }

internal fun Tracker.marked(
    habit: LoopHabit,
    day: Long,
    value: Int,
): Tracker = withValue(habit.id, day, value)
