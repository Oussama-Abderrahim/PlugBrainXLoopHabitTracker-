package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.loop.parseCsvRows

/**
 * The tracker as the text of its save file: one CSV line per habit, then one per check mark. Plain
 * text, so it needs no database and opens in any editor if something goes wrong.
 *
 * ```
 * PlugBrainTracker,1
 * Habit,<position>,<name>,<type>,<question>,<description>,<frequency>,<per days>,<color>,<unit>,<target type>,<target>,<archived>,<category>
 * Entry,<habit id>,<epoch day>,<value>
 * ```
 */
object TrackerCodec {
  private const val HEADER = "PlugBrainTracker"
  private const val VERSION = "1"
  private const val HABIT = "Habit"
  private const val ENTRY = "Entry"

  fun encode(tracker: Tracker): String = buildString {
    append(csvLine(listOf(HEADER, VERSION)))
    tracker.habits.forEach { append(csvLine(habitFields(it))) }
    tracker.entries.forEach { (id, days) ->
      days.toSortedMap().forEach { (day, value) -> append(csvLine(listOf(ENTRY, id, day.toString(), value.toString()))) }
    }
  }

  /** @throws IllegalArgumentException when [text] isn't a tracker save file. */
  fun decode(text: String): Tracker {
    val rows = parseCsvRows(text)
    require(rows.firstOrNull()?.firstOrNull() == HEADER) { "Not a tracker file" }
    val habits = rows.filter { it.firstOrNull() == HABIT }.mapNotNull(::habitOf)
    val entries = mutableMapOf<String, MutableMap<Long, Int>>()
    rows.filter { it.firstOrNull() == ENTRY }.mapNotNull(::entryOf).forEach { (id, day, value) ->
      entries.getOrPut(id) { mutableMapOf() }[day] = value
    }
    return Tracker(habits, entries)
  }

  @Suppress("MagicNumber") // The column order of an Entry line.
  private fun entryOf(row: List<String>): Triple<String, Long, Int>? {
    val day = row.getOrNull(2)?.toLongOrNull()
    val value = row.getOrNull(3)?.toIntOrNull()
    return if (day != null && value != null) Triple(row[1], day, value) else null
  }

  private fun habitFields(habit: LoopHabit): List<String> = listOf(
    HABIT,
    habit.position.toString(),
    habit.name,
    habit.type.name,
    habit.question,
    habit.description,
    habit.frequencyNumerator.toString(),
    habit.frequencyDenominator.toString(),
    habit.color,
    habit.unit,
    habit.targetType?.name.orEmpty(),
    habit.targetValue?.toString().orEmpty(),
    habit.isArchived.toString(),
    habit.category,
  )

  @Suppress("MagicNumber") // The column order of habitFields.
  private fun habitOf(row: List<String>): LoopHabit? {
    val type = LoopHabit.Type.entries.firstOrNull { it.name == row.getOrNull(3) }
    return if (row.size < HABIT_FIELDS || type == null) {
      null
    } else {
      LoopHabit(
        position = row[1].toIntOrNull() ?: 0,
        name = row[2],
        type = type,
        question = row[4],
        description = row[5],
        frequencyNumerator = row[6].toIntOrNull() ?: 1,
        frequencyDenominator = row[7].toIntOrNull() ?: 1,
        color = row[8],
        unit = row[9],
        targetType = LoopHabit.TargetType.entries.firstOrNull { it.name == row[10] },
        targetValue = row[11].toDoubleOrNull(),
        isArchived = row[12].toBoolean(),
        category = row[13],
      )
    }
  }

  private const val HABIT_FIELDS = 14
}

// Characters that make a CSV field need quotes.
private val QUOTED = setOf(',', '"', '\n', '\r')

/** One CSV line: fields with a comma, a quote or a line break are quoted, quotes doubled, as Loop writes them. */
internal fun csvLine(fields: List<String>): String =
  fields.joinToString(",") { field ->
    if (field.any { it in QUOTED }) "\"${field.replace("\"", "\"\"")}\"" else field
  } + "\n"
