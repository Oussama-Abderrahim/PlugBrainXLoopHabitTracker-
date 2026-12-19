package app.plugbrain.android.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.blocking.LimitRules
import app.plugbrain.android.datastore.getFightEnd
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.reminders.Reminders
import app.plugbrain.android.repository.AppLimitsRepository
import app.plugbrain.android.repository.BossRepository
import app.plugbrain.android.repository.MissedHabits
import app.plugbrain.android.stats.JournalRepository
import app.plugbrain.android.ui.boss.BossViewModel
import app.plugbrain.android.ui.boss.draft.BossDraftViewModel
import app.plugbrain.android.ui.challenges.presentation.GateViewModel
import app.plugbrain.android.ui.data.DataViewModel
import app.plugbrain.android.ui.habitpage.HabitPageViewModel
import app.plugbrain.android.ui.habits.editor.HabitEditorViewModel
import app.plugbrain.android.ui.habits.presentation.HabitsViewModel
import app.plugbrain.android.ui.main.presentation.MainScreenViewModel
import app.plugbrain.android.ui.onboarding.presentation.OnboardingViewModel
import app.plugbrain.android.ui.reminders.RemindersViewModel
import app.plugbrain.android.ui.report.BrainReportViewModel
import app.plugbrain.android.ui.selectapps.presentation.AppsSelectionViewModel
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
  viewModel { MainScreenViewModel(get(), get(), get(), get(), journal = get()) }
  viewModel {
    val misses = get<MissedHabits>()
    HabitsViewModel(
      get(),
      get(),
      get(),
      journal = get(),
      misses = misses.ledger,
      bossStatus = get<BossRepository>().status,
      settleMisses = { misses.settle() },
    )
  }
  viewModel { HabitEditorViewModel(get(), journal = get()) }
  viewModel { AppsSelectionViewModel(get(), get(), get(), journal = get(), startLimit = get<AppLimitsRepository>()::startLimit) }
  viewModel {
    val clock = get<Clock>()
    val fightEnd = get<DataStore<Preferences>>().getFightEnd()
    GateViewModel(get(), clock, get(), journal = get(), bossNeeded = fightEnd.map { !LimitRules.isFightOn(clock.today(), it) })
  }
  viewModel { BossDraftViewModel(get(), get()) }
  viewModel { BossViewModel(get(), get()) }
  viewModel { OnboardingViewModel(get(), get()) }
  viewModel { DataViewModel(get(), get(), get(), get()) }
  viewModel {
    val reminders = get<Reminders>()
    RemindersViewModel(get(), get(), get(), canNotify = reminders::canNotify, check = reminders::check)
  }
  viewModel {
    val journal = get<JournalRepository>()
    HabitPageViewModel(get(), journal::entries, get())
  }
  viewModel {
    val journal = get<JournalRepository>()
    val blockedApps = get<DataStore<Preferences>>().getUserSettings().map { it.distractiveApps }.distinctUntilChanged()
    BrainReportViewModel(get(), journal::entries, blockedApps, get())
  }
}
