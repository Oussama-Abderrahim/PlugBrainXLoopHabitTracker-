package app.plugbrain.android.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getBrainCountsFrom
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.reminders.Reminders
import app.plugbrain.android.repository.MissedHabits
import app.plugbrain.android.stats.JournalRepository
import app.plugbrain.android.ui.challenges.presentation.ArithChallengeViewModel
import app.plugbrain.android.ui.data.DataViewModel
import app.plugbrain.android.ui.habitpage.HabitPageViewModel
import app.plugbrain.android.ui.habits.editor.HabitEditorViewModel
import app.plugbrain.android.ui.habits.presentation.HabitsViewModel
import app.plugbrain.android.ui.main.presentation.MainScreenViewModel
import app.plugbrain.android.ui.onboarding.presentation.OnboardingViewModel
import app.plugbrain.android.ui.reminders.RemindersViewModel
import app.plugbrain.android.ui.report.BrainReportViewModel
import app.plugbrain.android.ui.selectapps.presentation.AppsSelectionViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
  viewModel { MainScreenViewModel(get(), get(), get(), get(), get(), get(), journal = get()) }
  viewModel {
    val misses = get<MissedHabits>()
    HabitsViewModel(
      get(),
      get(),
      get(),
      journal = get(),
      misses = misses.ledger,
      brainFrom = get<DataStore<Preferences>>().getBrainCountsFrom(),
      settleMisses = { misses.settle() },
    )
  }
  viewModel { HabitEditorViewModel(get(), journal = get()) }
  viewModel { AppsSelectionViewModel(get(), get(), get(), journal = get()) }
  viewModel { ArithChallengeViewModel(get(), get(), get(), get(), journal = get()) }
  viewModel { OnboardingViewModel(get(), get(), get()) }
  viewModel { DataViewModel(get(), get(), get(), get()) }
  viewModel {
    val reminders = get<Reminders>()
    RemindersViewModel(get(), get(), get(), get(), canNotify = reminders::canNotify, check = reminders::check)
  }
  viewModel {
    val journal = get<JournalRepository>()
    HabitPageViewModel(get(), journal::entries, get())
  }
  viewModel {
    val journal = get<JournalRepository>()
    val blockedApps = get<DataStore<Preferences>>().getUserSettings().map { it.distractiveApps }.distinctUntilChanged()
    BrainReportViewModel(get(), journal::entries, blockedApps, get(), brainFrom = get<DataStore<Preferences>>().getBrainCountsFrom())
  }
}
