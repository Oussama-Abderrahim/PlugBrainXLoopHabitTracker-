package app.plugbrain.android.datastore.model

import java.time.LocalTime

/**
 * What the reminders do. They're off until turned on, as they need Android's permission to notify.
 *
 * @param checkIn the time of the evening check-in, or null for none. It comes at that time even in
 *   the quiet hours: it was picked.
 * @param beforeWindowEnds a reminder before a habit's time of day ends, when it isn't done.
 * @param whenSlipping a reminder in the morning about a habit slipping or falling behind.
 * @param quietFrom no other reminder from this time to [quietUntil].
 * @param perDay the most reminders a day; the check-in keeps one of them.
 * @param mutedTags the tags whose habits get no reminder.
 */
data class ReminderSettings(
  val isOn: Boolean = false,
  val checkIn: LocalTime? = DEFAULT_CHECK_IN,
  val beforeWindowEnds: Boolean = true,
  val whenSlipping: Boolean = true,
  val quietFrom: LocalTime = DEFAULT_QUIET_FROM,
  val quietUntil: LocalTime = DEFAULT_QUIET_UNTIL,
  val perDay: Int = DEFAULT_PER_DAY,
  val mutedTags: Set<String> = emptySet(),
) {
  companion object {
    val DEFAULT_CHECK_IN: LocalTime = LocalTime.of(21, 0)
    val DEFAULT_QUIET_FROM: LocalTime = LocalTime.of(23, 0)
    val DEFAULT_QUIET_UNTIL: LocalTime = LocalTime.of(7, 0)
    const val DEFAULT_PER_DAY = 2
  }
}

/**
 * What the reminders did and keep: on [day], how many were [posted] and the ones [handled] (shown,
 * held back or with nothing to say), so none comes twice; the habits muted, each until a day; and
 * the last alert about each habit slipping.
 */
data class ReminderLog(
  val day: Long? = null,
  val posted: Int = 0,
  val handled: Set<String> = emptySet(),
  val mutedUntil: Map<String, Long> = emptyMap(),
  val alerts: Map<String, ReminderAlert> = emptyMap(),
) {
  /** The log as it stands on [today]: a new day starts with nothing posted or handled. */
  fun on(today: Long): ReminderLog = if (day == today) this else copy(day = today, posted = 0, handled = emptySet())

  fun isMuted(habitId: String, today: Long): Boolean = (mutedUntil[habitId] ?: Long.MIN_VALUE) >= today
}

/** An alert about a habit: the [day] it came, and how the habit was doing, its health's name. */
data class ReminderAlert(
  val day: Long,
  val health: String,
)
