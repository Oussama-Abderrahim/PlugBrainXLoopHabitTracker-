package app.plugbrain.android.onboarding

import androidx.lifecycle.SavedStateHandle
import app.plugbrain.android.datastore.hasSavedSetup
import app.plugbrain.android.repository.PermissionsRepository
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.testing.awaitMatching
import app.plugbrain.android.ui.onboarding.presentation.OnboardingStep
import app.plugbrain.android.ui.onboarding.presentation.OnboardingViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class OnboardingViewModelTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private val granted = PermissionsState(accessibilityPermission = true, usageStatsPermission = true)
    private val savedStateHandle = SavedStateHandle()

    private val viewModel by lazy {
        rule.cleared(
            OnboardingViewModel(
                permissionsRepository =
                    mock<PermissionsRepository> {
                        on { getPermissions() } doReturn flowOf(granted)
                    },
                savedStateHandle = savedStateHandle,
            ),
        )
    }

    @Test
    fun `next walks through every step in order`() {
        assertEquals(OnboardingStep.Welcome, viewModel.step.value)

        viewModel.next()
        assertEquals(OnboardingStep.Permissions, viewModel.step.value)
        viewModel.next()
        assertEquals(OnboardingStep.Apps, viewModel.step.value)
        assertFalse(viewModel.isFinished.value)
    }

    @Test
    fun `back goes to the previous step and leaves from welcome`() {
        viewModel.next()

        assertTrue(viewModel.back())
        assertEquals(OnboardingStep.Welcome, viewModel.step.value)
        assertFalse(viewModel.back())
        assertEquals(OnboardingStep.Welcome, viewModel.step.value)
    }

    @Test
    fun `the step is restored after process death`() {
        savedStateHandle["onboarding_step"] = OnboardingStep.Permissions

        assertEquals(OnboardingStep.Permissions, viewModel.step.value)
        viewModel.next()
        assertEquals(OnboardingStep.Apps, savedStateHandle.get<OnboardingStep>("onboarding_step"))
    }

    @Test
    fun `refreshing permissions reads them again`() {
        viewModel.refreshPermissions()

        runBlocking { viewModel.permissions.awaitMatching { it == granted } }
    }

    @Test
    fun `next on the last step finishes`() {
        savedStateHandle["onboarding_step"] = OnboardingStep.Apps

        viewModel.next()

        runBlocking { viewModel.isFinished.awaitMatching { it } }
    }

    @Test
    fun `skipping finishes without saving anything`() {
        runBlocking {
            viewModel.finish()

            assertTrue(viewModel.isFinished.value)
            assertFalse(rule.dataStore.hasSavedSetup().first())
        }
    }
}
