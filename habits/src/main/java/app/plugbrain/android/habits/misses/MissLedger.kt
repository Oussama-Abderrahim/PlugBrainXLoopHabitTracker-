package app.plugbrain.android.habits.misses

/**
 * A must on one [day], once it ended: its time of day, or the day. [minutes] is its reward then, what
 * missing it costs. [isCharged] while those minutes are out of the time bank. [inTime] while it's
 * ticked: done by the end, or ticked later, which counts as done in time too.
 *
 * [isPeriod] for a must due a few times a week or month, whose period ended that day: it's charged
 * [short] times, once for each time it's short.
 */
data class TimedDay(
  val habitId: String,
  val day: Long,
  val minutes: Int,
  val isCharged: Boolean,
  val inTime: Boolean,
  val short: Int = 1,
  val isPeriod: Boolean = false,
) {
  /** What it costs now: [minutes] for each time short while charged, else nothing. */
  val cost: Int get() = if (isCharged) minutes * short else 0
}

/**
 * The musts settled ([Misses]), yesterday's and today's, and when the misses were last looked
 * at, [checkedAt]: null before the first look.
 */
data class MissLedger(
  val checkedAt: Long? = null,
  val days: List<TimedDay> = emptyList(),
) {
  fun of(habitId: String, day: Long): TimedDay? = days.firstOrNull { it.habitId == habitId && it.day == day }

  /** The minutes missing [habitId] on [day] costs now, 0 when it costs nothing. */
  fun lost(habitId: String, day: Long): Int = of(habitId, day)?.cost ?: 0

  /** The minutes the musts missed on [day] cost now. */
  fun lostOn(day: Long): Int = days.filter { it.day == day }.sumOf { it.cost }

  /** The musts missed on [day] that cost minutes now. */
  fun chargedOn(day: Long): List<TimedDay> = days.filter { it.day == day && it.cost > 0 }

  /**
   * As text to save: a line with [checkedAt], then a line per day. The habit's id comes last, as it
   * can hold any character.
   *
   * ```
   * checked,<millis>
   * day,<epoch day>,<minutes>,<charged 0 or 1>,<in time 0 or 1>,<habit id>
   * period,<epoch day>,<minutes>,<charged 0 or 1>,<in time 0 or 1>,<times short>,<habit id>
   * ```
   */
  fun encode(): String = buildString {
    checkedAt?.let { append("$CHECKED,$it\n") }
    days.forEach {
      val fields = "${it.day},${it.minutes},${flag(it.isCharged)},${flag(it.inTime)}"
      append(if (it.isPeriod) "$PERIOD,$fields,${it.short},${it.habitId}\n" else "$DAY,$fields,${it.habitId}\n")
    }
  }

  companion object {
    private const val CHECKED = "checked"
    private const val DAY = "day"
    private const val PERIOD = "period"
    private const val DAY_FIELDS = 5
    private const val PERIOD_FIELDS = 6

    /** The ledger saved as [text]; an empty one for none, and lines it can't read left out. */
    @Suppress("MagicNumber") // A period line has the times short before the habit's id.
    fun decode(text: String?): MissLedger {
      val lines = text.orEmpty().lines().map { it.substringBefore(',') to it.substringAfter(',', "") }
      val checkedAt = lines.firstOrNull { it.first == CHECKED }?.second?.toLongOrNull()
      val days = lines.mapNotNull { (kind, rest) ->
        when (kind) {
          DAY -> rest.split(',', limit = DAY_FIELDS).takeIf { it.size == DAY_FIELDS }?.let { dayOf(it, short = "1", isPeriod = false) }
          PERIOD -> rest.split(',', limit = PERIOD_FIELDS).takeIf { it.size == PERIOD_FIELDS }?.let { dayOf(it.take(4) + it[5], short = it[4], isPeriod = true) }
          else -> null
        }
      }
      return MissLedger(checkedAt, days)
    }

    // A day from its fields: day, minutes, charged, in time, habit id.
    @Suppress("MagicNumber") // The fields, in order.
    private fun dayOf(fields: List<String>, short: String, isPeriod: Boolean): TimedDay? {
      val day = fields[0].toLongOrNull()
      val minutes = fields[1].toIntOrNull()
      val times = short.toIntOrNull()
      val habitId = fields[4].takeIf { it.isNotEmpty() }
      return if (day == null || minutes == null || times == null) {
        null
      } else {
        habitId?.let { TimedDay(it, day, minutes, isCharged = fields[2] == "1", inTime = fields[3] == "1", short = times, isPeriod = isPeriod) }
      }
    }

    private fun flag(value: Boolean) = if (value) "1" else "0"
  }
}
