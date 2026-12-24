package app.plugbrain.android.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.BuildConfig
import app.plugbrain.android.appsusage.InstalledAppsRepository
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.habits.HabitPicker
import app.plugbrain.android.habits.MyHabits
import app.plugbrain.android.habits.tracker.isInSeason
import app.plugbrain.android.reminders.Reminders
import app.plugbrain.android.repository.AppLimitsRepository
import app.plugbrain.android.repository.AwayRepository
import app.plugbrain.android.repository.BossRepository
import app.plugbrain.android.repository.ChallengeSource
import app.plugbrain.android.repository.HabitChallengeRepository
import app.plugbrain.android.repository.HabitRepository
import app.plugbrain.android.repository.HabitTicks
import app.plugbrain.android.repository.MissedHabits
import app.plugbrain.android.repository.PermissionsRepository
import app.plugbrain.android.repository.ReviewRepository
import app.plugbrain.android.repository.ShopRepository
import app.plugbrain.android.repository.TimeBankAccess
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.stats.BackupFolder
import app.plugbrain.android.stats.DailyStats
import app.plugbrain.android.stats.DataExport
import app.plugbrain.android.stats.DayClose
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.stats.JournalRepository
import app.plugbrain.android.ui.boss.BossPictures
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import app.plugbrain.android.watch.BlockingWatch
import app.plugbrain.android.watch.OverdueCharges
import app.plugbrain.android.widgets.HomeWidgets
import java.io.File
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.bind
import org.koin.dsl.module

val repositoryModule = module {
  single { InstalledAppsRepository(androidContext()) }
  single { TrackerRepository(File(androidContext().filesDir, "tracker.csv"), starter = MyHabits.starter) }
  single {
    val tracker = get<TrackerRepository>()
    val clock = get<Clock>()
    // A seasonal habit is only asked for in its season.
    HabitRepository { tracker.current().let { checks -> checks.toHabits().filter { checks.isInSeason(it.id, clock.today()) } } }
  }
  // Habits unlock the apps.
  single<ChallengeSource> {
    HabitChallengeRepository(
      dataStore = get(),
      habitRepository = get(),
      clock = get(),
      picker = HabitPicker(slotHabitsFirst = MyHabits.SLOT_HABITS_FIRST),
      tracker = get(),
      journal = get(),
    )
  }
  single { PermissionsRepository(androidContext()) }
  single { AppLimitsRepository(get(), get(), get(), journal = get()) } bind TimeBankAccess::class
  single { MissedHabits(get(), get(), get(), get(), journal = get()) }
  single { BossRepository(get(), get(), get(), journal = get()) }
  single { BossPictures(androidContext()) }
  single { HabitTicks(get(), get(), get(), get(), get(), journal = get(), misses = get(), boss = get()) }
  single {
    val misses = get<MissedHabits>()
    ShopRepository(get(), get(), get(), get(), get(), get(), journal = get(), missedMinutes = { habitId, day -> misses.ledger.first().lost(habitId, day) })
  }
  single { HomeWidgets(androidContext(), get(), get(), get(), get(), get()) }
  single { Reminders(androidContext(), get(), get(), get(), get(), get(), get(), get(), get()) }
  single { AwayRepository(get(), get(), get(), journal = get()) }
  single {
    val journal = get<JournalRepository>()
    ReviewRepository(
      tracker = get(),
      dataStore = get(),
      clock = get(),
      journal = journal,
      entries = journal::entries,
      blockedApps = get<DataStore<Preferences>>().getUserSettings().map { it.distractiveApps }.distinctUntilChanged(),
      results = get<BossRepository>().results,
    )
  }
  single { BlockingWatch(androidContext(), get(), get(), get(), get()) }
  single { OverdueCharges(androidContext(), get()) }
  single { JournalRepository(File(androidContext().filesDir, "journal.csv"), get()) } bind Journal::class
  single { DayClose(get(), get(), get(), get(), hasUsageAccess = get<PermissionsRepository>()::hasUsageAccess) }
  single {
    val installedApps = get<InstalledAppsRepository>()
    DataExport(
      tracker = get(),
      journal = get(),
      dataStore = get(),
      appLabels = { installedApps.getInstalledApps().first().associate { it.packageName to it.name } },
      clock = get(),
      versionName = BuildConfig.VERSION_NAME,
    )
  }
  single { BackupFolder(androidContext().contentResolver, get(), get(), get()) }
  single { DailyStats(get(), get(), get()) }
}
