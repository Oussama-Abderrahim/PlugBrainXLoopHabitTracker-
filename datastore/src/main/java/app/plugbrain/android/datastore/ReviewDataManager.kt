package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val REVIEW_SENT_KEY = longPreferencesKey("review_sent")
private val REVIEW_SEEN_KEY = longPreferencesKey("review_seen")

/** The Thursday, as an epoch day, of the last weekly review told in a notification; null before the first. */
fun DataStore<Preferences>.getReviewSent(): Flow<Long?> = data.map { it[REVIEW_SENT_KEY] }.distinctUntilChanged()

/** The Thursday of the last weekly review opened; null before the first. */
fun DataStore<Preferences>.getReviewSeen(): Flow<Long?> = data.map { it[REVIEW_SEEN_KEY] }.distinctUntilChanged()

suspend fun DataStore<Preferences>.setReviewSent(thursday: Long) {
  edit { it[REVIEW_SENT_KEY] = thursday }
}

suspend fun DataStore<Preferences>.setReviewSeen(thursday: Long) {
  edit { it[REVIEW_SEEN_KEY] = thursday }
}
