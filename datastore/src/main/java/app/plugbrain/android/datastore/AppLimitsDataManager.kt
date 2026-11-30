package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.TimeBank
import app.plugbrain.android.blocking.Unlocks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val APP_LIMIT_PREFIX = "app_limit_"
private const val APP_UNLOCKS_PREFIX = "app_unlocks_"
private const val SEPARATOR = ':'

// How many numbers the saved unlocks and bank hold: "day:count:allowed" and "day:minutes".
private const val UNLOCKS_PARTS = 3
private const val BANK_PARTS = 2
private val TIME_BANK_KEY = stringPreferencesKey("time_bank")

/** Free use a day for a blocked app the user hasn't set a limit for. */
const val DEFAULT_DAILY_LIMIT_MINUTES = 15

private fun appLimitKey(packageName: String) = stringPreferencesKey(APP_LIMIT_PREFIX + packageName)

private fun appUnlocksKey(packageName: String) = stringPreferencesKey(APP_UNLOCKS_PREFIX + packageName)

/** The limit of each blocked app: the one the user set, or [DEFAULT_DAILY_LIMIT_MINUTES] a day. */
fun DataStore<Preferences>.getAppLimits(): Flow<Map<String, AppLimit>> =
  data.map { prefs ->
    (prefs[BLOCKED_APPS_KEY] ?: emptySet()).associateWith { packageName ->
      prefs[appLimitKey(packageName)]?.let(::decodeLimit) ?: AppLimit(DEFAULT_DAILY_LIMIT_MINUTES)
    }
  }

suspend fun DataStore<Preferences>.setAppLimit(packageName: String, limit: AppLimit) {
  edit { prefs -> prefs[appLimitKey(packageName)] = limit.dailyLimitMinutes.toString() }
}

/** Today's time bank, as last saved; its balance is zero on any other day. */
fun DataStore<Preferences>.getTimeBank(): Flow<TimeBank?> = data.map { prefs -> prefs[TIME_BANK_KEY]?.let(::decodeBank) }

/** Adds [minutes] earned on [today] to the time bank. */
suspend fun DataStore<Preferences>.depositToTimeBank(today: Long, minutes: Int) {
  edit { prefs ->
    val bank = prefs[TIME_BANK_KEY]?.let(::decodeBank) ?: TimeBank(today, 0)
    prefs[TIME_BANK_KEY] = encodeBank(bank.deposit(today, minutes))
  }
}

/**
 * Takes [minutes] out of [today]'s time bank, in one edit so two spends can't both use the same
 * minutes. @return false, changing nothing, when the bank doesn't have that many.
 */
suspend fun DataStore<Preferences>.withdrawFromTimeBank(today: Long, minutes: Int): Boolean {
  var withdrawn = false
  edit { prefs ->
    val after = (prefs[TIME_BANK_KEY]?.let(::decodeBank) ?: TimeBank(today, 0)).withdraw(today, minutes)
    if (after != null) {
      prefs[TIME_BANK_KEY] = encodeBank(after)
      withdrawn = true
    }
  }
  return withdrawn
}

/** Takes back up to [minutes] from [today]'s time bank, for a habit unticked: whatever is left of them. */
suspend fun DataStore<Preferences>.takeBackFromTimeBank(today: Long, minutes: Int) {
  edit { prefs ->
    val bank = prefs[TIME_BANK_KEY]?.let(::decodeBank) ?: TimeBank(today, 0)
    prefs[TIME_BANK_KEY] = encodeBank(bank.takeBack(today, minutes))
  }
}

private fun encodeBank(bank: TimeBank) = "${bank.day}$SEPARATOR${bank.minutes}"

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
private fun decodeLimit(saved: String): AppLimit? =
  saved.substringBefore(SEPARATOR).toIntOrNull()?.let { runCatching { AppLimit(it) }.getOrNull() }

private fun decodeBank(saved: String): TimeBank? {
  val parts = saved.split(SEPARATOR).mapNotNull { it.toLongOrNull() }
  return if (parts.size == BANK_PARTS) TimeBank(day = parts[0], minutes = parts[1].toInt()) else null
}

private fun decodeUnlocks(saved: String): Unlocks? {
  val parts = saved.split(SEPARATOR).mapNotNull { it.toLongOrNull() }
  return if (parts.size == UNLOCKS_PARTS) Unlocks(day = parts[0], count = parts[1].toInt(), allowedMinutes = parts[2]) else null
}
