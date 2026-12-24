package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.loop.parseCsvRows
import app.plugbrain.android.habits.season.Season
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeParseException

/**
 * The tracker as the text of its save file: one CSV line per habit, one per habit set up here, then
 * one per check mark. Plain text, so it needs no database and opens in any editor if something goes
 * wrong.
 *
 * ```
 * PlugBrainTracker,2
 * Habit,<position>,<name>,<type>,<question>,<description>,<frequency>,<per days>,<color>,<unit>,<target type>,<target>,<archived>,<category>,<id>
 * Setup,<habit id>,<COUNTER or CONFIRM>,<target>,<text>,<from>,<until>,<reward minutes>,<unused>,<weekdays>,<BONUS or empty>,<season or empty>
 * Entry,<habit id>,<epoch day>,<value>
 * Shield,<habit id>,<epoch day>
 * Ramadan,<days its start is moved by>
 * Away,<first epoch day>,<last epoch day>
 * ```
 *
 * Weekdays are ISO numbers, Monday 1, separated by spaces ("1 3 5"). Version 1 files have neither
 * ids, which then come from the names, nor setups; older version 2 files have no weekdays or bonus
 * columns, nor shields bought in the shop, nor seasons, and older versions of the app ignore them. The unused column held a gate level, which
 * habits no longer have; it's written empty and ignored.
 */
object TrackerCodec {
  private const val HEADER = "PlugBrainTracker"
  private const val VERSION = "2"
  private const val HABIT = "Habit"
  private const val SETUP = "Setup"
  private const val ENTRY = "Entry"
  private const val SHIELD = "Shield"
  private const val RAMADAN = "Ramadan"
  private const val AWAY = "Away"
  private const val COUNTER = "COUNTER"
  private const val CONFIRM = "CONFIRM"
  private const val BONUS = "BONUS"

  fun encode(tracker: Tracker): String = buildString {
    append(csvLine(listOf(HEADER, VERSION)))
    tracker.habits.forEach { append(csvLine(habitFields(it))) }
    tracker.setups.forEach { (id, setup) -> append(csvLine(setupFields(id, setup))) }
    tracker.entries.forEach { (id, days) ->
      days.toSortedMap().forEach { (day, value) -> append(csvLine(listOf(ENTRY, id, day.toString(), value.toString()))) }
    }
    tracker.shields.forEach { (id, days) -> days.forEach { day -> append(csvLine(listOf(SHIELD, id, day.toString()))) } }
    if (tracker.ramadanShift != 0) append(csvLine(listOf(RAMADAN, tracker.ramadanShift.toString())))
    tracker.away.forEach { append(csvLine(listOf(AWAY, it.first.toString(), it.last.toString()))) }
  }

  /** @throws IllegalArgumentException when [text] isn't a tracker save file. */
  fun decode(text: String): Tracker {
    val rows = parseCsvRows(text)
    require(rows.firstOrNull()?.firstOrNull() == HEADER) { "Not a tracker file" }
    val habits = rows.filter { it.firstOrNull() == HABIT }.mapNotNull(::habitOf)
    val setups = rows.filter { it.firstOrNull() == SETUP }.mapNotNull(::setupOf).toMap()
    val entries = mutableMapOf<String, MutableMap<Long, Int>>()
    rows.filter { it.firstOrNull() == ENTRY }.mapNotNull(::entryOf).forEach { (id, day, value) ->
      entries.getOrPut(id) { mutableMapOf() }[day] = value
    }
    val shields = rows.filter { it.firstOrNull() == SHIELD }
      .mapNotNull { row -> row.getOrNull(2)?.toLongOrNull()?.let { row[1] to it } }
      .groupBy({ it.first }, { it.second })
    val shift = rows.firstOrNull { it.firstOrNull() == RAMADAN }?.getOrNull(1)?.toIntOrNull() ?: 0
    val away = rows.filter { it.firstOrNull() == AWAY }
      .mapNotNull { row -> row.getOrNull(1)?.toLongOrNull()?.let { first -> row.getOrNull(2)?.toLongOrNull()?.let { first..it } } }
      .filterNot { it.isEmpty() }
      .sortedBy { it.first }
    return Tracker(habits, entries, setups, shields, shift, away)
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
    habit.id,
  )

  @Suppress("MagicNumber") // The column order of habitFields.
  private fun habitOf(row: List<String>): LoopHabit? {
    val type = LoopHabit.Type.entries.firstOrNull { it.name == row.getOrNull(3) }
    return if (row.size < HABIT_FIELDS || type == null) {
      null
    } else {
      val habit = LoopHabit(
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
      row.getOrNull(HABIT_FIELDS)?.takeIf { it.isNotBlank() }?.let { habit.copy(id = it) } ?: habit
    }
  }

  private fun setupFields(id: String, setup: HabitSetup): List<String> = listOf(
    SETUP,
    id,
    if (setup.task is HabitTask.Counter) COUNTER else CONFIRM,
    setup.task.target.toString(),
    setup.task.text,
    setup.window?.start?.toString().orEmpty(),
    setup.window?.end?.toString().orEmpty(),
    setup.rewardMinutes.toString(),
    "",
    setup.weekdays.sorted().joinToString(" ") { it.value.toString() },
    if (setup.isBonus) BONUS else "",
    setup.season?.name.orEmpty(),
  )

  @Suppress("MagicNumber") // The column order of setupFields.
  private fun setupOf(row: List<String>): Pair<String, HabitSetup>? {
    val task = row.takeIf { it.size >= SETUP_FIELDS }?.let { taskOf(kind = it[2], target = it[3], text = it[4]) }
    return task?.let {
      row[1] to HabitSetup(
        task = it,
        window = windowOf(row[5], row[6]),
        rewardMinutes = (row[7].toIntOrNull() ?: Habit.DEFAULT_REWARD_MINUTES).coerceAtLeast(0),
        weekdays = weekdaysOf(row.getOrNull(9).orEmpty()),
        isBonus = row.getOrNull(10) == BONUS,
        season = Season.entries.firstOrNull { season -> season.name == row.getOrNull(11) },
      )
    }
  }

  private fun taskOf(kind: String, target: String, text: String): HabitTask? = when (kind) {
    COUNTER -> target.toIntOrNull()?.takeIf { it > 0 }?.let { HabitTask.Counter(text = text, target = it) }
    CONFIRM -> HabitTask.Confirm(text)
    else -> null
  }

  private fun windowOf(start: String, end: String): TimeWindow? {
    val from = timeOf(start)
    val until = timeOf(end)
    return if (from != null && until != null && from != until) TimeWindow(from, until) else null
  }

  private fun timeOf(text: String): LocalTime? =
    try {
      LocalTime.parse(text)
    } catch (_: DateTimeParseException) {
      null
    }

  private const val HABIT_FIELDS = 14
  private const val SETUP_FIELDS = 9
}

// The days of "1 3 5", ISO numbers from Monday 1; anything else is left out.
private fun weekdaysOf(text: String): Set<DayOfWeek> =
  text.split(' ').mapNotNull { it.toIntOrNull()?.takeIf { day -> day in 1..DayOfWeek.entries.size }?.let(DayOfWeek::of) }.toSet()

// Characters that make a CSV field need quotes.
private val QUOTED = setOf(',', '"', '\n', '\r')

/** One CSV line: fields with a comma, a quote or a line break are quoted, quotes doubled, as Loop writes them. */
internal fun csvLine(fields: List<String>): String =
  fields.joinToString(",") { field ->
    if (field.any { it in QUOTED }) "\"${field.replace("\"", "\"\"")}\"" else field
  } + "\n"
