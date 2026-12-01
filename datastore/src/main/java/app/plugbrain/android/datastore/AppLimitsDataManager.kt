package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.blocking.Unlocks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val APP_LIMIT_PREFIX = "app_limit_"
private const val APP_UNLOCKS_PREFIX = "app_unlocks_"
private const val SEPARATOR = ':'

// How many numbers the saved unlocks hold: "day:count:allowed".
private const val UNLOCKS_PARTS = 3

/** Free use a day for a blocked app the user hasn't set a limit for. */
const val DEFAULT_DAILY_LIMIT_MINUTES = 15

private fun appLimitKey(packageName: String) = stringPreferencesKey(APP_LIMIT_PREFIX + packageName)

private fun appUnlocksKey(packageName: String) = stringPreferencesKey(APP_UNLOCKS_PREFIX + packageName)

/**
 * The limit of each blocked app: the user's, or [DEFAULT_DAILY_LIMIT_MINUTES] a day, with a change
 * waiting for tomorrow if one was made today.
 */
fun DataStore<Preferences>.getAppLimits(): Flow<Map<String, DayLocked<AppLimit>>> =
  data.map { prefs ->
    (prefs[BLOCKED_APPS_KEY] ?: emptySet()).associateWith { packageName -> savedLimit(prefs, packageName) }
  }

/** Changes an app's daily limit on [today]: today keeps the limit it has, [limit] applies from tomorrow. */
suspend fun DataStore<Preferences>.setAppLimit(packageName: String, limit: AppLimit, today: Long) {
  edit { prefs ->
    val changed = savedLimit(prefs, packageName).changedTo(limit, today)
    prefs[appLimitKey(packageName)] = encodeDayLocked(changed.map { it.dailyLimitMinutes })
  }
}

private fun savedLimit(prefs: Preferences, packageName: String): DayLocked<AppLimit> =
  prefs[appLimitKey(packageName)]?.let(::decodeLimit) ?: DayLocked(AppLimit(DEFAULT_DAILY_LIMIT_MINUTES))

/** The last day's unlocks of each app that was unlocked; the rules ignore days other than today. */
fun DataStore<Preferences>.getAppUnlocks(): Flow<Map<String, Unlocks>> =
  data.map { prefs ->
    prefs.asMap().entries.mapNotNull { (key, value) ->
      val packageName = key.name.takeIf { it.startsWith(APP_UNLOCKS_PREFIX) }?.removePrefix(APP_UNLOCKS_PREFIX)
      val unlocks = (value as? String)?.let(::decodeUnlocks)
      if (packageName != null && unlocks != null) packageName to unlocks else null
    }.toMap()
  }

suspend fun DataStore<Preferences>.setAppUnlocks(packageName: String, unlocks: Unlocks) {
  edit { prefs ->
    prefs[appUnlocksKey(packageName)] = listOf(unlocks.day, unlocks.count, unlocks.allowedMinutes).joinToString("$SEPARATOR")
  }
}

// The daily limit comes first; older versions saved their minutes per unlock after it.
// "30" or "30;45;20426"; before limits were locked for the day, "45", and earlier "45:8" with minutes per unlock.
private fun decodeLimit(saved: String): DayLocked<AppLimit>? =
  decodeDayLocked(saved) { it.substringBefore(SEPARATOR).toIntOrNull() }
    ?.takeIf { it.current >= 0 && (it.next ?: 0) >= 0 }
    ?.map(::AppLimit)

private fun decodeUnlocks(saved: String): Unlocks? {
  val parts = saved.split(SEPARATOR).mapNotNull { it.toLongOrNull() }
  return if (parts.size == UNLOCKS_PARTS) Unlocks(day = parts[0], count = parts[1].toInt(), allowedMinutes = parts[2]) else null
}
