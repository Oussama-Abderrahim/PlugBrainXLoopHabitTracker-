package app.plugbrain.android

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getDayStart
import app.plugbrain.android.di.appsUsageModule
import app.plugbrain.android.di.challengesModule
import app.plugbrain.android.di.dataStoreModule
import app.plugbrain.android.di.repositoryModule
import app.plugbrain.android.di.viewModelModule
import app.plugbrain.android.reminders.Reminders
import app.plugbrain.android.repository.brainCountsFrom
import app.plugbrain.android.stats.DailyStats
import app.plugbrain.android.util.SystemClock
import app.plugbrain.android.watch.BlockingWatch
import app.plugbrain.android.widgets.HomeWidgets
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext.startKoin
import timber.log.Timber

class MainApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
    startKoin {
      androidLogger()
      androidContext(this@MainApplication)
      modules(
        dataStoreModule,
        viewModelModule,
        repositoryModule,
        appsUsageModule,
        challengesModule,
      )
    }
    keepDayStartUpdated(get())
    // Home-screen widgets follow every tick and every banked minute while the app runs.
    get<HomeWidgets>().keepUpdated(appScope)
    // Reminders: the alarm for the next one, and the ones shown kept up to date with the ticks.
    get<Reminders>().keepUpdated(appScope)
    // The days that ended while the app wasn't running go into the journal.
    get<DailyStats>().runIfNewDay()
    // Whether blocking still runs, looked at each morning and afternoon.
    get<BlockingWatch>().keepLooking()
    // The day the Brain counts from, picked once there's a history.
    appScope.launch { brainCountsFrom(get(), get(), get()) }
  }

  // The clock knows when the day starts before anything asks it what day it is, then follows changes.
  private fun keepDayStartUpdated(dataStore: DataStore<Preferences>) {
    SystemClock.dayStarts = runBlocking { dataStore.getDayStart().first() }
    appScope.launch { dataStore.getDayStart().collect { SystemClock.dayStarts = it } }
  }

  private val appScope =
    CoroutineScope(
      SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, error -> Timber.e(error, "Background update failed") },
    )
}
