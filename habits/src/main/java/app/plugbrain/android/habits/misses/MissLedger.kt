package app.plugbrain.android.habits.misses

/**
 * A must with a time of day, on one [day], once that time ended. [minutes] is its reward then,
 * what missing it costs. [isCharged] while those minutes are out of the time bank. [inTime] when it
 * was done by the end, or ticked later and said to be done in time.
 */
data class TimedDay(
  val habitId: String,
  val day: Long,
  val minutes: Int,
  val isCharged: Boolean,
  val inTime: Boolean,
)

/**
 * The timed musts settled ([Misses]), yesterday's and today's, and when the misses were last looked
 * at, [checkedAt]: null before the first look.
 */
data class MissLedger(
  val checkedAt: Long? = null,
  val days: List<TimedDay> = emptyList(),
) {
  fun of(habitId: String, day: Long): TimedDay? = days.firstOrNull { it.habitId == habitId && it.day == day }

  /** The minutes missing [habitId] on [day] costs now, 0 when it costs nothing. */
  fun lost(habitId: String, day: Long): Int = of(habitId, day)?.takeIf { it.isCharged }?.minutes ?: 0

  /** The ledger once [habitId]'s [day] is said to be done in time, ticked late: the next look gives its minutes back. */
  fun doneInTime(habitId: String, day: Long): MissLedger =
    copy(days = days.map { if (it.habitId == habitId && it.day == day) it.copy(inTime = true) else it })

  /** The minutes the musts missed on [day] cost now. */
  fun lostOn(day: Long): Int = days.filter { it.day == day && it.isCharged }.sumOf { it.minutes }

  /**
   * As text to save: a line with [checkedAt], then a line per day. The habit's id comes last, as it
   * can hold any character.
   *
   * ```
   * checked,<millis>
   * day,<epoch day>,<minutes>,<charged 0 or 1>,<in time 0 or 1>,<habit id>
   * ```
   */
  fun encode(): String = buildString {
    checkedAt?.let { append("$CHECKED,$it\n") }
    days.forEach { append("$DAY,${it.day},${it.minutes},${flag(it.isCharged)},${flag(it.inTime)},${it.habitId}\n") }
  }

  companion object {
    private const val CHECKED = "checked"
    private const val DAY = "day"
    private const val DAY_FIELDS = 6

    /** The ledger saved as [text]; an empty one for none, and lines it can't read left out. */
    @Suppress("MagicNumber") // The fields of a day line, in order.
    fun decode(text: String?): MissLedger {
      val lines = text.orEmpty().lines().map { it.split(',', limit = DAY_FIELDS) }
      val checkedAt = lines.firstOrNull { it.first() == CHECKED }?.getOrNull(1)?.toLongOrNull()
      val days = lines.filter { it.first() == DAY && it.size == DAY_FIELDS }.mapNotNull { fields ->
        val day = fields[1].toLongOrNull()
        val minutes = fields[2].toIntOrNull()
        if (day == null || minutes == null || fields[5].isEmpty()) {
          null
        } else {
          TimedDay(habitId = fields[5], day = day, minutes = minutes, isCharged = fields[3] == "1", inTime = fields[4] == "1")
        }
      }
      return MissLedger(checkedAt, days)
    }

    private fun flag(value: Boolean) = if (value) "1" else "0"
  }
}
