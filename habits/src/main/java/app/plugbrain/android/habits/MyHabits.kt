package app.plugbrain.android.habits

import app.plugbrain.android.habits.loop.LoopHabit.Companion.LOOP_ID_PREFIX
import java.time.LocalTime

/**
 * The habits the app asks for, and how. Edit this file to try other settings:
 *
 * - **target**: how many taps a counter takes.
 * - **level**: the difficulty level a habit comes up at. Each unlock raises the level by one, time
 *   away lowers it, and habits of the same level come up at random.
 * - **window**: the daily time slot a habit is limited to, `TimeWindow(start, end)`, or null for any
 *   time. A slot can cross midnight, e.g. 23:00 to 05:00.
 * - [SLOT_HABITS_FIRST]: whether a habit in its open slot comes before everything else.
 *
 * These are the first three picked from the Loop Habit Tracker export (2026-11-29). Ids are the Loop
 * names, so completions can be written back to Loop later. In Loop they are yes/no habits, so
 * targets, levels and slots are set here.
 */
object MyHabits {
  /**
   * True: while a habit's slot is open and it isn't done today, every block asks for it, whatever
   * the level. False: it only joins the habits of its level during its slot.
   */
  const val SLOT_HABITS_FIRST = true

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
    task = HabitTask.Counter(text = "أستغفر الله العظيم الذي لا إله إلا هو الحي القيوم وأتوب إليه", target = 100),
  )

  val NafilatAdduha = Habit(
    id = LOOP_ID_PREFIX + "🛐 نافلة الضحى",
    name = "🛐 نافلة الضحى",
    level = 0,
    task = HabitTask.Confirm(text = "صلِّ ركعتي الضحى"),
    // Fixed times inside Duha for most of the year, from a little after sunrise to before Dhuhr.
    window = TimeWindow(start = LocalTime.of(9, 0), end = LocalTime.of(11, 30)),
  )

  val all: List<Habit> = listOf(SubhanallahWabihamdih, Istighfar, NafilatAdduha)
}
