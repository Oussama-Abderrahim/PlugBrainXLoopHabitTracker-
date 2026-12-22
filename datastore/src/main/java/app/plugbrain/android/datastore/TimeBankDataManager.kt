package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.plugbrain.android.blocking.TimeBank
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val TIME_BANK_KEY = stringPreferencesKey("time_bank")
private const val SEPARATOR = ':'

// How many numbers the saved bank holds: "day:minutes:owed at the day's start", or only the first
// two, as saved before.
private const val BANK_PARTS = 3
private const val OLD_BANK_PARTS = 2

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

/** Moves [minutes] for musts missed before [today], as part of what the day started owing ([TimeBank.carried]). */
suspend fun DataStore<Preferences>.carryIntoTimeBank(today: Long, minutes: Int) {
  edit { prefs ->
    val bank = prefs[TIME_BANK_KEY]?.let(::decodeBank) ?: TimeBank(today, 0)
    prefs[TIME_BANK_KEY] = encodeBank(bank.carried(today, minutes))
  }
}

/** Takes [minutes] back from [today]'s time bank, for a habit unticked: below zero if they were spent. */
suspend fun DataStore<Preferences>.takeBackFromTimeBank(today: Long, minutes: Int) {
  edit { prefs ->
    val bank = prefs[TIME_BANK_KEY]?.let(::decodeBank) ?: TimeBank(today, 0)
    prefs[TIME_BANK_KEY] = encodeBank(bank.takeBack(today, minutes))
  }
}

private fun encodeBank(bank: TimeBank) = "${bank.day}$SEPARATOR${bank.minutes}$SEPARATOR${bank.startedOwing}"

private fun decodeBank(saved: String): TimeBank? {
  val parts = saved.split(SEPARATOR).mapNotNull { it.toLongOrNull() }
  return if (parts.size == BANK_PARTS || parts.size == OLD_BANK_PARTS) {
    TimeBank(day = parts[0], minutes = parts[1].toInt(), startedOwing = parts.getOrNull(2)?.toInt() ?: 0)
  } else {
    null
  }
}
