package app.plugbrain.android.datastore

import app.plugbrain.android.blocking.DayLocked

private const val PART_SEPARATOR = ';'

// How many numbers a value with a change for tomorrow holds: "current;next;from day".
private const val CHANGED_PARTS = 3

/** "30", or "30;45;20426" when it changes to 45 from day 20426. */
internal fun encodeDayLocked(value: DayLocked<Int>): String =
  listOfNotNull(value.current, value.next, value.next?.let { value.nextFromDay }).joinToString("$PART_SEPARATOR")

/**
 * Reads [encodeDayLocked]'s text, or null for anything else. [current] reads the first part, so a
 * value saved before it could change, such as an old "45:8" limit, still reads.
 */
internal fun decodeDayLocked(saved: String, current: (String) -> Int?): DayLocked<Int>? {
  val parts = saved.split(PART_SEPARATOR)
  val now = current(parts[0]) ?: return null
  val next = parts.getOrNull(1)?.toIntOrNull()
  val from = parts.getOrNull(2)?.toLongOrNull()
  return if (parts.size == CHANGED_PARTS && next != null && from != null) DayLocked(now, next, from) else DayLocked(now)
}

internal fun <T, R> DayLocked<T>.map(transform: (T) -> R): DayLocked<R> = DayLocked(transform(current), next?.let(transform), nextFromDay)
