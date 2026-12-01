package app.plugbrain.android.blocking

/**
 * A setting locked for the day, like an app's daily limit: it can be changed as often as wanted, but
 * a change only applies from the next day, so today's can't be loosened on the spot.
 *
 * @param current the value until [nextFromDay].
 * @param next the value changed to, from [nextFromDay] (an epoch day) on; null when nothing changed.
 */
data class DayLocked<T>(
  val current: T,
  val next: T? = null,
  val nextFromDay: Long = 0,
) {
  /** The value in effect on [day]. */
  fun on(day: Long): T = if (next != null && day >= nextFromDay) next else current

  /** The change waiting for tomorrow, as seen on [today]; null when there's none. */
  fun pending(today: Long): T? = next?.takeIf { today < nextFromDay }

  /** After changing it to [value] on [today]: today keeps what it had, [value] applies from tomorrow. */
  fun changedTo(value: T, today: Long): DayLocked<T> {
    val inEffect = on(today)
    return if (value == inEffect) DayLocked(inEffect) else DayLocked(inEffect, value, today + 1)
  }
}
