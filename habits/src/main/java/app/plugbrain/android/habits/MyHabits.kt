package app.plugbrain.android.habits

import app.plugbrain.android.habits.loop.LoopHabit.Companion.LOOP_ID_PREFIX
import java.time.LocalTime

/**
 * The first habits picked from the Loop Habit Tracker export (2026-11-29): two adhkar counted on
 * the spot, and one prayer with its own time slot. Ids are the Loop names, so completions can be
 * written back to Loop later. In Loop these are yes/no habits; the targets are set here.
 */
object MyHabits {
  /**
   * Duha runs from a little after sunrise to a little before Dhuhr. These fixed times sit inside it
   * most of the year until the slot is worked out from the day's prayer times.
   */
  val DuhaWindow = TimeWindow(start = LocalTime.of(9, 0), end = LocalTime.of(11, 30))

  val SubhanallahWabihamdih = Habit(
    id = LOOP_ID_PREFIX + "📿 سبحان الله وبحمده",
    name = "📿 سبحان الله وبحمده",
    level = 0,
    task = HabitTask.Counter(text = "سبحان الله وبحمده", target = 100),
  )

  val Istighfar = Habit(
    id = LOOP_ID_PREFIX + "📿 أستغفر الله العظيم",
    name = "📿 أستغفر الله العظيم",
    level = 1,
    task = HabitTask.Counter(
      text = "أستغفر الله العظيم الذي لا إله إلا هو الحي القيوم وأتوب إليه",
      target = 100,
      // A longer phrase, so a slower floor between counts.
      minMillisPerStep = 1_000,
    ),
  )

  val NafilatAdduha = Habit(
    id = LOOP_ID_PREFIX + "🛐 نافلة الضحى",
    name = "🛐 نافلة الضحى",
    level = 0,
    task = HabitTask.Confirm(text = "صلِّ ركعتي الضحى"),
    window = DuhaWindow,
  )

  val all: List<Habit> = listOf(SubhanallahWabihamdih, Istighfar, NafilatAdduha)
}
