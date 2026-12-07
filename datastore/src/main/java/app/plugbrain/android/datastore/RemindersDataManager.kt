package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.plugbrain.android.datastore.model.ReminderAlert
import app.plugbrain.android.datastore.model.ReminderLog
import app.plugbrain.android.datastore.model.ReminderSettings
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val REMINDERS_ON_KEY = booleanPreferencesKey("reminders_on")
private val CHECK_IN_KEY = intPreferencesKey("reminders_check_in")
private val WINDOW_KEY = booleanPreferencesKey("reminders_window")
private val SLIPPING_KEY = booleanPreferencesKey("reminders_slipping")
private val QUIET_FROM_KEY = intPreferencesKey("reminders_quiet_from")
private val QUIET_UNTIL_KEY = intPreferencesKey("reminders_quiet_until")
private val PER_DAY_KEY = intPreferencesKey("reminders_per_day")
private val MUTED_TAGS_KEY = stringSetPreferencesKey("reminders_muted_tags")
private val LOG_DAY_KEY = longPreferencesKey("reminders_day")
private val LOG_POSTED_KEY = intPreferencesKey("reminders_posted")
private val LOG_HANDLED_KEY = stringSetPreferencesKey("reminders_handled")

// One key per habit, as a habit's id can hold any character.
private const val MUTED_PREFIX = "reminder_mute_"
private const val ALERT_PREFIX = "reminder_alert_"

// The check-in saved as this when turned off.
private const val NO_CHECK_IN = -1
private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

fun DataStore<Preferences>.getReminderSettings(): Flow<ReminderSettings> =
  data.map { prefs ->
    ReminderSettings(
      isOn = prefs[REMINDERS_ON_KEY] ?: false,
      checkIn = when (val minutes = prefs[CHECK_IN_KEY]) {
        null -> ReminderSettings.DEFAULT_CHECK_IN
        NO_CHECK_IN -> null
        else -> timeOf(minutes)
      },
      beforeWindowEnds = prefs[WINDOW_KEY] ?: true,
      whenSlipping = prefs[SLIPPING_KEY] ?: true,
      quietFrom = prefs[QUIET_FROM_KEY]?.let(::timeOf) ?: ReminderSettings.DEFAULT_QUIET_FROM,
      quietUntil = prefs[QUIET_UNTIL_KEY]?.let(::timeOf) ?: ReminderSettings.DEFAULT_QUIET_UNTIL,
      perDay = prefs[PER_DAY_KEY] ?: ReminderSettings.DEFAULT_PER_DAY,
      mutedTags = prefs[MUTED_TAGS_KEY].orEmpty(),
    )
  }

suspend fun DataStore<Preferences>.setReminderSettings(settings: ReminderSettings) {
  edit { prefs ->
    prefs[REMINDERS_ON_KEY] = settings.isOn
    prefs[CHECK_IN_KEY] = settings.checkIn?.let(::minutesOf) ?: NO_CHECK_IN
    prefs[WINDOW_KEY] = settings.beforeWindowEnds
    prefs[SLIPPING_KEY] = settings.whenSlipping
    prefs[QUIET_FROM_KEY] = minutesOf(settings.quietFrom)
    prefs[QUIET_UNTIL_KEY] = minutesOf(settings.quietUntil)
    prefs[PER_DAY_KEY] = settings.perDay
    prefs[MUTED_TAGS_KEY] = settings.mutedTags
  }
}

fun DataStore<Preferences>.getReminderLog(): Flow<ReminderLog> = data.map(::readLog)

/** Changes the reminders' log at once, so a reminder shown and a mute saved never undo each other. */
suspend fun DataStore<Preferences>.updateReminderLog(change: (ReminderLog) -> ReminderLog) {
  edit { prefs -> writeLog(prefs, change(readLog(prefs))) }
}

private fun readLog(prefs: Preferences): ReminderLog {
  val muted = mutableMapOf<String, Long>()
  val alerts = mutableMapOf<String, ReminderAlert>()
  prefs.asMap().forEach { (key, value) ->
    when {
      key.name.startsWith(MUTED_PREFIX) -> (value as? Long)?.let { muted[key.name.removePrefix(MUTED_PREFIX)] = it }
      key.name.startsWith(ALERT_PREFIX) -> (value as? String)?.let(::alertOf)?.let { alerts[key.name.removePrefix(ALERT_PREFIX)] = it }
    }
  }
  return ReminderLog(prefs[LOG_DAY_KEY], prefs[LOG_POSTED_KEY] ?: 0, prefs[LOG_HANDLED_KEY].orEmpty(), muted, alerts)
}

private fun writeLog(prefs: MutablePreferences, log: ReminderLog) {
  log.day?.let { prefs[LOG_DAY_KEY] = it }
  prefs[LOG_POSTED_KEY] = log.posted
  prefs[LOG_HANDLED_KEY] = log.handled
  prefs.asMap().keys.filter { it.name.startsWith(MUTED_PREFIX) || it.name.startsWith(ALERT_PREFIX) }.forEach { prefs.remove(it) }
  log.mutedUntil.forEach { (habitId, day) -> prefs[longPreferencesKey(MUTED_PREFIX + habitId)] = day }
  log.alerts.forEach { (habitId, alert) -> prefs[stringPreferencesKey(ALERT_PREFIX + habitId)] = "${alert.day} ${alert.health}" }
}

private fun alertOf(saved: String): ReminderAlert? {
  val (day, health) = saved.split(' ', limit = 2).takeIf { it.size == 2 } ?: return null
  return day.toLongOrNull()?.let { ReminderAlert(it, health) }
}

private fun minutesOf(time: LocalTime): Int = time.hour * MINUTES_PER_HOUR + time.minute

private fun timeOf(minutes: Int): LocalTime = Math.floorMod(minutes, MINUTES_PER_DAY).let { LocalTime.of(it / MINUTES_PER_HOUR, it % MINUTES_PER_HOUR) }
