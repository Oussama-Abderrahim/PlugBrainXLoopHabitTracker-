package app.plugbrain.android.di

import app.plugbrain.android.appsusage.InstalledAppsRepository
import app.plugbrain.android.repository.ChallengeSource
import app.plugbrain.android.repository.HabitChallengeRepository
import app.plugbrain.android.repository.HabitRepository
import app.plugbrain.android.repository.MathChallengeRepository
import app.plugbrain.android.repository.PermissionsRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val repositoryModule = module {
  single { InstalledAppsRepository(androidContext()) }
  single { MathChallengeRepository(get(), get()) }
  single { HabitRepository() }
  // Habits unlock the apps; math is only the fallback when no habit is left to ask.
  single<ChallengeSource> {
    HabitChallengeRepository(
      dataStore = get(),
      habitRepository = get(),
      math = get<MathChallengeRepository>(),
      clock = get(),
    )
  }
  single { PermissionsRepository(androidContext()) }
}
