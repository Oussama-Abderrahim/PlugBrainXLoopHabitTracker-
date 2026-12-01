package app.plugbrain.android.di

import app.plugbrain.android.ui.challenges.presentation.ArithChallengeViewModel
import app.plugbrain.android.ui.habits.editor.HabitEditorViewModel
import app.plugbrain.android.ui.habits.presentation.HabitsViewModel
import app.plugbrain.android.ui.main.presentation.MainScreenViewModel
import app.plugbrain.android.ui.onboarding.presentation.OnboardingViewModel
import app.plugbrain.android.ui.selectapps.presentation.AppsSelectionViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
  viewModel { MainScreenViewModel(get(), get(), get(), get(), get(), get()) }
  viewModel { HabitsViewModel(get(), get(), get()) }
  viewModel { HabitEditorViewModel(get()) }
  viewModel { AppsSelectionViewModel(get(), get(), get()) }
  viewModel { ArithChallengeViewModel(get(), get(), get(), get()) }
  viewModel { OnboardingViewModel(get(), get(), get()) }
}
