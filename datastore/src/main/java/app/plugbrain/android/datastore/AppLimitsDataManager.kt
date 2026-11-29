package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.Unlocks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val APP_LIMIT_PREFIX = "app_limit_"
private const val APP_UNLOCKS_PREFIX = "app_unlocks_"
private const val SEPARATOR = ':'

// How many numbers each saved value holds: "daily:unlock" and "day:count:allowed".
private const val LIMIT_PARTS = 2
private const val UNLOCKS_PARTS = 3

/** Free use a day for a blocked app the user hasn't set a limit for. */
const val DEFAULT_DAILY_LIMIT_MINUTES = 15

private fun appLimitKey(packageName: String) = stringPreferencesKey(APP_LIMIT_PREFIX + packageName)

private fun appUnlocksKey(packageName: String) = stringPreferencesKey(APP_UNLOCKS_PREFIX + packageName)

/**
 * The limit of each blocked app: the one the user set, or [DEFAULT_DAILY_LIMIT_MINUTES] a day with
 * the onboarding's block interval as the minutes per unlock.
 */
fun DataStore<Preferences>.getAppLimits(): Flow<Map<String, AppLimit>> =
  data.map { prefs ->
    val defaultUnlockMinutes = (prefs[BLOCK_INTERVAL_KEY] ?: DEFAULT_BLOCK_INTERVAL).coerceAtLeast(1)
    (prefs[BLOCKED_APPS_KEY] ?: emptySet()).associateWith { packageName ->
      prefs[appLimitKey(packageName)]?.let(::decodeLimit) ?: AppLimit(DEFAULT_DAILY_LIMIT_MINUTES, defaultUnlockMinutes)
    }
  }

suspend fun DataStore<Preferences>.setAppLimit(packageName: String, limit: AppLimit) {
  edit { prefs -> prefs[appLimitKey(packageName)] = "${limit.dailyLimitMinutes}$SEPARATOR${limit.unlockMinutes}" }
}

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

private fun decodeLimit(saved: String): AppLimit? {
  val parts = saved.split(SEPARATOR).mapNotNull { it.toIntOrNull() }
  return if (parts.size == LIMIT_PARTS) runCatching { AppLimit(parts[0], parts[1]) }.getOrNull() else null
}

private fun decodeUnlocks(saved: String): Unlocks? {
  val parts = saved.split(SEPARATOR).mapNotNull { it.toLongOrNull() }
  return if (parts.size == UNLOCKS_PARTS) Unlocks(day = parts[0], count = parts[1].toInt(), allowedMinutes = parts[2]) else null
}
