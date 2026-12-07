package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import java.time.LocalDate
import java.util.Locale

/**
 * The tracker as plain tables for an export, one fact a row, so a spreadsheet or a script reads it
 * without knowing the save file: the habits with their setup, and every check mark.
 */
object TrackerTables {
  /** One row per habit, archived ones too, with its setup and its score on [today]. */
  fun habits(tracker: Tracker, today: Long): String = buildString {
    append(csvLine(HABIT_COLUMNS))
    tracker.habits.sortedBy { it.position }.forEach { habit ->
      val setup = tracker.setup(habit.id) ?: return@forEach
      append(
        csvLine(
          listOf(
            habit.id,
            habit.name.trim(),
            habit.category,
            habit.color,
            if (setup.task is HabitTask.Counter) "counter" else "tick",
            setup.task.target.toString(),
            setup.task.text,
            setup.rewardMinutes.toString(),
            setup.window?.start?.toString().orEmpty(),
            setup.window?.end?.toString().orEmpty(),
            setup.level.toString(),
            "${habit.frequencyNumerator}/${habit.frequencyDenominator}",
            habit.isArchived.toString(),
            String.format(Locale.ROOT, "%.4f", tracker.score(habit.id, today)),
          ),
        ),
      )
    }
  }

  /** One row per check mark: the date, the habit and what was marked. */
  fun checkmarks(tracker: Tracker): String = buildString {
    append(csvLine(listOf("date", "habit", "value")))
    tracker.entries.toSortedMap().forEach { (habitId, days) ->
      days.toSortedMap().forEach { (day, value) ->
        append(csvLine(listOf(LocalDate.ofEpochDay(day).toString(), habitId, valueName(value))))
      }
    }
  }

  /** A check mark's value in words: done, done_auto (by Loop's frequency), not_done or skipped. */
  fun valueName(value: Int): String = when (value) {
    Checkmark.YES_MANUAL -> "done"
    Checkmark.YES_AUTO -> "done_auto"
    Checkmark.NO -> "not_done"
    Checkmark.SKIP -> "skipped"
    else -> value.toString()
  }

  /** A setup in a few words, for the journal: "counter 100, 10 min, 05:00-12:00, level 1". */
  fun describe(setup: HabitSetup, tag: String = ""): String = listOfNotNull(
    if (setup.task is HabitTask.Counter) "counter ${setup.task.target}" else "tick",
    "${setup.rewardMinutes} min",
    setup.window?.let { "${it.start}-${it.end}" },
    "level ${setup.level}",
    tag.takeIf { it.isNotBlank() }?.let { "tag $it" },
  ).joinToString(", ")

  private val HABIT_COLUMNS = listOf(
    "id", "name", "tag", "color", "kind", "target", "text", "reward_minutes", "from", "until", "level",
    "frequency", "archived", "score",
  )
}
