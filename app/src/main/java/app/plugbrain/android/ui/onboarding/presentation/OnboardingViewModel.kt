package app.plugbrain.android.ui.onboarding.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.repository.PermissionsRepository
import app.plugbrain.android.repository.model.PermissionsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val STEP_KEY = "onboarding_step"

class OnboardingViewModel(
  private val permissionsRepository: PermissionsRepository,
  private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

  // Kept in the saved state so rotation and process death return to the same step.
  val step: StateFlow<OnboardingStep> = savedStateHandle.getStateFlow(STEP_KEY, OnboardingStep.Welcome)

  private val _permissions = MutableStateFlow(PermissionsState())
  val permissions: StateFlow<PermissionsState> = _permissions.asStateFlow()

  private val _isFinished = MutableStateFlow(false)
  val isFinished: StateFlow<Boolean> = _isFinished.asStateFlow()

  fun refreshPermissions() {
    viewModelScope.launch {
      permissionsRepository.getPermissions().collect { _permissions.value = it }
    }
  }

  fun next() {
    val next = step.value.next()
    if (next == null) finish() else savedStateHandle[STEP_KEY] = next
  }

  /** Goes to the previous step; false on the first step, where Back leaves the app. */
  fun back(): Boolean {
    val previous = step.value.previous() ?: return false
    savedStateHandle[STEP_KEY] = previous
    return true
  }

  /** Done, or skipped: the apps picked are saved as they're picked. */
  fun finish() {
    _isFinished.value = true
  }
}
