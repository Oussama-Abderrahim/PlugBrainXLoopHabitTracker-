package app.plugbrain.android.di

import app.plugbrain.android.reminders.Reminders
import app.plugbrain.android.ui.challenges.presentation.ArithChallengeViewModel
import app.plugbrain.android.ui.data.DataViewModel
import app.plugbrain.android.ui.habits.editor.HabitEditorViewModel
import app.plugbrain.android.ui.habits.presentation.HabitsViewModel
import app.plugbrain.android.ui.main.presentation.MainScreenViewModel
import app.plugbrain.android.ui.onboarding.presentation.OnboardingViewModel
import app.plugbrain.android.ui.reminders.RemindersViewModel
import app.plugbrain.android.ui.selectapps.presentation.AppsSelectionViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
  viewModel { MainScreenViewModel(get(), get(), get(), get(), get(), get(), journal = get()) }
  viewModel { HabitsViewModel(get(), get(), get(), journal = get()) }
  viewModel { HabitEditorViewModel(get(), journal = get()) }
  viewModel { AppsSelectionViewModel(get(), get(), get(), journal = get()) }
  viewModel { ArithChallengeViewModel(get(), get(), get(), get(), journal = get()) }
  viewModel { OnboardingViewModel(get(), get(), get()) }
  viewModel { DataViewModel(get(), get(), get(), get()) }
  viewModel {
    val reminders = get<Reminders>()
    RemindersViewModel(get(), get(), get(), get(), canNotify = reminders::canNotify, check = reminders::check)
  }
}
