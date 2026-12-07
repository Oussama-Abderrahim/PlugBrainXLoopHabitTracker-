package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Whether the user already set something up: apps to block. */
fun DataStore<Preferences>.hasSavedSetup(): Flow<Boolean> = data.map { !it[BLOCKED_APPS_KEY].isNullOrEmpty() }
