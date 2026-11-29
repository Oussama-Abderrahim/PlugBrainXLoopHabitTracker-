package app.plugbrain.android.habits

import app.plugbrain.android.habits.HabitTask.Counter

/**
 * Habits to start with until the user's own are imported from Loop Habit Tracker: adhkar counted on
 * a تسبيح counter, lighter ones at the low levels and longer ones at the high levels.
 */
object StarterHabits {
  val all: List<Habit> = listOf(
    Habit(id = "starter-subhanallah", name = "تسبيح", level = 0, task = Counter(text = "سبحان الله", target = 33)),
    Habit(id = "starter-alhamdulillah", name = "تحميد", level = 0, task = Counter(text = "الحمد لله", target = 33)),
    Habit(id = "starter-allahuakbar", name = "تكبير", level = 0, task = Counter(text = "الله أكبر", target = 33)),
    Habit(
      id = "starter-subhanallah-wabihamdih",
      name = "سبحان الله وبحمده",
      level = 1,
      task = Counter(text = "سبحان الله وبحمده", target = 100),
    ),
    Habit(
      id = "starter-salat-alannabi",
      name = "الصلاة على النبي ﷺ",
      level = 1,
      task = Counter(text = "اللهم صل وسلم على نبينا محمد", target = 100),
    ),
    Habit(
      id = "starter-hawqala",
      name = "حوقلة",
      level = 1,
      task = Counter(text = "لا حول ولا قوة إلا بالله", target = 100),
    ),
    Habit(
      id = "starter-istighfar",
      name = "استغفار",
      level = 2,
      task = Counter(text = "أستغفر الله العظيم الذي لا إله إلا هو الحي القيوم وأتوب إليه", target = 100),
    ),
    Habit(
      id = "starter-tahlil",
      name = "تهليل",
      level = 2,
      task = Counter(
        text = "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير",
        target = 100,
      ),
    ),
  )
}
