package app.plugbrain.android.habits

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.loop.LoopHabit.Companion.LOOP_ID_PREFIX
import app.plugbrain.android.habits.tracker.Tracker

/**
 * Presets for the four counted adhkar: their setup until it's edited in the app, and the habits a new
 * install starts with. Habits are otherwise set up in the app. What a setup holds:
 *
 * - **target**: how many taps a counter takes.
 * - **level**: the difficulty level a habit comes up at. Each unlock at a gate raises the level by
 *   one, time away lowers it, and habits of the same level come up at random.
 * - **rewardMinutes**: what finishing it adds to the day's time bank, spent on apps at the gate.
 * - **window**: a daily time slot the habit is limited to, `TimeWindow(start, end)`, or none for any
 *   time. A slot can cross midnight, e.g. 23:00 to 05:00.
 *
 * [SLOT_HABITS_FIRST] says whether a habit in its open slot comes before everything else at the gate.
 *
 * For now these are the four counted adhkar from the Loop Habit Tracker export (2026-11-29), each a
 * hundred on the tasbih counter, the longer phrases one level up and worth more time. Ids are the
 * Loop names, so a habit finished here is ticked in the Habits tab under the same habit.
 */
object MyHabits {
  /**
   * True: while a habit's slot is open and it isn't done today, every block asks for it, whatever
   * the level. False: it only joins the habits of its level during its slot.
   */
  const val SLOT_HABITS_FIRST = true

  private const val SHORT_REWARD = 10
  private const val LONG_REWARD = 15

  val SubhanallahWabihamdih = Habit(
    id = LOOP_ID_PREFIX + "📿 سبحان الله وبحمده",
    name = "📿 سبحان الله وبحمده",
    level = 0,
    task = HabitTask.Counter(text = "سبحان الله وبحمده", target = 100),
    rewardMinutes = SHORT_REWARD,
  )

  val SalatAlaNnabi = Habit(
    id = LOOP_ID_PREFIX + "📿 الصلاة على النبي",
    name = "📿 الصلاة على النبي",
    level = 0,
    task = HabitTask.Counter(text = "اللهم صل وسلم على نبينا محمد", target = 100),
    rewardMinutes = SHORT_REWARD,
  )

  val Istighfar = Habit(
    id = LOOP_ID_PREFIX + "📿 أستغفر الله العظيم",
    name = "📿 أستغفر الله العظيم",
    level = 1,
    task = HabitTask.Counter(text = "أستغفر الله العظيم الذي لا إله إلا هو الحي القيوم وأتوب إليه", target = 100),
    rewardMinutes = LONG_REWARD,
  )

  val Tahlil = Habit(
    id = LOOP_ID_PREFIX + "📿 وحده لا شريك له",
    name = "📿 وحده لا شريك له",
    level = 1,
    task = HabitTask.Counter(text = "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير", target = 100),
    rewardMinutes = LONG_REWARD,
  )

  val all: List<Habit> = listOf(SubhanallahWabihamdih, SalatAlaNnabi, Istighfar, Tahlil)

  // Loop's blue, as in the export.
  private const val STARTER_COLOR = "#039BE5"

  /** What a new install starts with, before any import: these four, ready for the gate. */
  val starter: Tracker = Tracker(
    habits = all.mapIndexed { index, habit ->
      LoopHabit(name = habit.name, type = LoopHabit.Type.YES_NO, position = index + 1, color = STARTER_COLOR, id = habit.id)
    },
  )
}
