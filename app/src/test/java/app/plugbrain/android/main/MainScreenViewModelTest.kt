package app.plugbrain.android.main

import app.plugbrain.android.appsusage.InstalledAppsRepository
import app.plugbrain.android.appsusage.model.InstalledApp
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.datastore.DEFAULT_DAILY_LIMIT_MINUTES
import app.plugbrain.android.datastore.addDistractiveApp
import app.plugbrain.android.datastore.setAppLimit
import app.plugbrain.android.datastore.settleFight
import app.plugbrain.android.datastore.startFight
import app.plugbrain.android.repository.PermissionsRepository
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.testing.RecordingAppsUsageStats
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.testing.awaitMatching
import app.plugbrain.android.ui.main.presentation.AppToday
import app.plugbrain.android.ui.main.presentation.DashboardStatus
import app.plugbrain.android.ui.main.presentation.MainScreenState
import app.plugbrain.android.ui.main.presentation.MainScreenViewModel
import app.plugbrain.android.ui.main.presentation.RequiredPermission
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.time.LocalTime

private const val ONE_MINUTE = 60_000L
private const val ONE_DAY = 24 * 60 * ONE_MINUTE

class MainScreenViewModelTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private val instagram = InstalledApp("Instagram", "com.instagram.android")
    private val youtube = InstalledApp("YouTube", "com.google.android.youtube")
    private val calculator = InstalledApp("Calculator", "com.android.calculator2")

    private val allGranted =
        PermissionsState(
            accessibilityPermission = true,
            usageStatsPermission = true,
            batteryOptimizationExemption = true,
            systemAlertWindow = true,
        )

    private val permissions = MutableStateFlow(allGranted)
    private val usage = RecordingAppsUsageStats()

    // A boss fight on, so the apps keep their limits; between fights they have none.
    @Before
    fun fightOn() {
        runBlocking { rule.dataStore.startFight("walter", end = Clock.System.today() + 3) }
    }

    private val viewModel by lazy {
        rule.cleared(
            MainScreenViewModel(
                installedAppsRepository =
                    mock<InstalledAppsRepository> {
                        on { getInstalledApps() } doReturn flowOf(listOf(calculator, instagram, youtube))
                    },
                permissionsRepository =
                    mock<PermissionsRepository> {
                        on { getPermissions() } doReturn permissions
                    },
                dataStore = rule.dataStore,
                appsUsageStats = usage,
            ),
        )
    }

    @Test
    fun `shows each blocked app's use today against its limit`() {
        runBlocking {
            rule.dataStore.addDistractiveApp(instagram.packageName)
            rule.dataStore.addDistractiveApp(youtube.packageName)
            // Set yesterday, so it's today's limit.
            rule.dataStore.setAppLimit(youtube.packageName, AppLimit(dailyLimitMinutes = 30), today = Clock.System.today() - 1)
            usage.usageByPackage = mapOf(instagram.packageName to 3 * ONE_MINUTE, youtube.packageName to 12 * ONE_MINUTE)

            val state = refreshAndAwait { it.blockedApps.size == 2 }

            assertEquals(listOf(instagram, youtube), state.blockedApps)
            assertEquals(
                listOf(
                    AppToday(instagram, AppLimit(DEFAULT_DAILY_LIMIT_MINUTES), usedMinutes = 3, allowedMinutes = 15),
                    AppToday(youtube, AppLimit(30), usedMinutes = 12, allowedMinutes = 30),
                ),
                state.appsToday,
            )
            assertEquals(DashboardStatus.Active(15, 45), state.status)
            val query = usage.queries.last()
            assertEquals(setOf(instagram.packageName, youtube.packageName), query.filterPackages)
        }
    }

    @Test
    fun `a limit changed today is tomorrow's, and today keeps its own`() {
        runBlocking {
            rule.dataStore.addDistractiveApp(youtube.packageName)
            viewModel.updateAppLimit(youtube.packageName, AppLimit(60))
            viewModel.updateAppLimit(youtube.packageName, AppLimit(0))

            val day = refreshAndAwait { it.appsToday.firstOrNull()?.nextLimit == AppLimit(0) }.appsToday.single()

            assertEquals(AppLimit(DEFAULT_DAILY_LIMIT_MINUTES), day.limit)
            assertEquals(15L, day.allowedMinutes)
        }
    }

    @Test
    fun `between boss fights the blocked apps have no minutes, and the next boss is asked for`() {
        runBlocking {
            rule.dataStore.addDistractiveApp(youtube.packageName)
            rule.dataStore.settleFight("")

            val state = refreshAndAwait { it.needsBoss }

            assertEquals(AppLimit(DEFAULT_DAILY_LIMIT_MINUTES), state.appsToday.single().limit)
            assertEquals(0L, state.appsToday.single().allowedMinutes)
        }
    }

    @Test
    fun `a new day start is tomorrow's too`() {
        runBlocking {
            viewModel.updateDayStart(LocalTime.of(4, 0))

            val state = refreshAndAwait { it.nextDayStart != null }

            assertEquals(LocalTime.MIDNIGHT, state.dayStart)
            assertEquals(LocalTime.of(4, 0), state.nextDayStart)
        }
    }

    @Test
    fun `usage is counted from the start of the day`() {
        runBlocking {
            rule.dataStore.addDistractiveApp(instagram.packageName)

            refreshAndAwait { it.blockedApps.isNotEmpty() }

            val query = usage.queries.last()
            assertTrue(query.endTime - query.startTime in 0 until ONE_DAY)
        }
    }

    @Test
    fun `no blocked app asks to pick some`() {
        runBlocking {
            val state = refreshAndAwait()

            assertEquals(DashboardStatus.NothingToBlock(DEFAULT_DAILY_LIMIT_MINUTES), state.status)
            assertTrue(state.blockedApps.isEmpty())
        }
    }

    @Test
    fun `every app over its limit locks the apps and shows the habit level`() {
        runBlocking {
            rule.dataStore.addDistractiveApp(instagram.packageName)
            usage.usageByPackage = mapOf(instagram.packageName to 20 * ONE_MINUTE)

            val state = refreshAndAwait { it.status is DashboardStatus.AppsLocked }

            assertEquals(DashboardStatus.AppsLocked(awayMinutes = null), state.status)
        }
    }

    @Test
    fun `a missing permission pauses PlugBrain and battery optimization is flagged`() {
        runBlocking {
            permissions.value = allGranted.copy(usageStatsPermission = false, batteryOptimizationExemption = false)

            val state = refreshAndAwait()

            assertEquals(DashboardStatus.Paused(RequiredPermission.UsageAccess), state.status)
            assertTrue(state.isBatteryOptimized)
        }
    }

    @Test
    fun `granting a permission updates the dashboard`() {
        runBlocking {
            permissions.value = allGranted.copy(accessibilityPermission = false)
            refreshAndAwait { it.status is DashboardStatus.Paused }

            permissions.value = allGranted

            refreshAndAwait { it.status is DashboardStatus.NothingToBlock }
        }
    }

    @Test
    fun `an app's new limit is saved and shown as tomorrow's`() {
        runBlocking {
            rule.dataStore.addDistractiveApp(instagram.packageName)
            refreshAndAwait { it.appsToday.isNotEmpty() }

            viewModel.updateAppLimit(instagram.packageName, AppLimit(dailyLimitMinutes = 60))

            val day = checkNotNull(viewModel.mainScreenState.awaitMatching { it?.appsToday?.firstOrNull()?.nextLimit == AppLimit(60) })
            assertEquals(AppLimit(DEFAULT_DAILY_LIMIT_MINUTES), day.appsToday.single().limit)
        }
    }

    @Test
    fun `onboarding shows on a fresh install`() {
        runBlocking {
            permissions.value = PermissionsState()

            assertTrue(viewModel.needsOnboarding())
        }
    }

    @Test
    fun `onboarding is skipped once part of the setup was saved`() {
        runBlocking {
            permissions.value = PermissionsState()
            rule.dataStore.addDistractiveApp(instagram.packageName)

            assertFalse(viewModel.needsOnboarding())
        }
    }

    @Test
    fun `onboarding is skipped when every required permission is granted`() {
        runBlocking {
            assertFalse(viewModel.needsOnboarding())
        }
    }

    private suspend fun refreshAndAwait(predicate: (MainScreenState) -> Boolean = { true }): MainScreenState {
        viewModel.refresh()
        return checkNotNull(viewModel.mainScreenState.awaitMatching { it != null && predicate(it) })
    }
}
