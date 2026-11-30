package app.plugbrain.android.main

import app.plugbrain.android.appsusage.model.InstalledApp
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.ui.main.presentation.AppToday
import app.plugbrain.android.ui.main.presentation.DashboardStatus
import app.plugbrain.android.ui.main.presentation.RequiredPermission
import app.plugbrain.android.ui.main.presentation.dashboardStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardStatusTest {
    private val allGranted =
        PermissionsState(
            accessibilityPermission = true,
            usageStatsPermission = true,
            systemAlertWindow = true,
        )

    private fun day(
        used: Long,
        allowed: Long,
    ) = AppToday(InstalledApp("App", "com.example.app$used"), AppLimit(allowed.toInt(), 10), used, allowed)

    private val underLimits = listOf(day(used = 4, allowed = 15), day(used = 10, allowed = 30))

    private fun status(
        permissions: PermissionsState = allGranted,
        appsToday: List<AppToday> = underLimits,
        awayMinutes: Long? = 6,
    ) = dashboardStatus(
        permissions = permissions,
        appsToday = appsToday,
        awayMinutes = awayMinutes,
        dailyLimit = 15,
        challengeLevel = 4,
        maxChallengeLevel = 15,
    )

    @Test
    fun `a missing permission pauses PlugBrain whatever else is true`() {
        assertEquals(
            DashboardStatus.Paused(RequiredPermission.Accessibility),
            status(permissions = allGranted.copy(accessibilityPermission = false), appsToday = emptyList()),
        )
        assertEquals(
            DashboardStatus.Paused(RequiredPermission.UsageAccess),
            status(permissions = allGranted.copy(usageStatsPermission = false)),
        )
        assertEquals(
            DashboardStatus.Paused(RequiredPermission.Overlay),
            status(permissions = allGranted.copy(systemAlertWindow = false)),
        )
    }

    @Test
    fun `a blocking service that Android stopped pauses PlugBrain until it's turned back on`() {
        assertEquals(
            DashboardStatus.Paused(RequiredPermission.AccessibilityStopped),
            status(permissions = allGranted.copy(accessibilityRunning = false)),
        )
    }

    @Test
    fun `battery optimisation alone does not pause PlugBrain`() {
        assertEquals(
            DashboardStatus.Active(usedMinutes = 14, allowedMinutes = 45, nextChallengeLevel = 4, maxChallengeLevel = 15),
            status(permissions = allGranted.copy(batteryOptimizationExemption = false)),
        )
    }

    @Test
    fun `no blocked apps asks the user to choose some`() {
        assertEquals(DashboardStatus.NothingToBlock(blockInterval = 15), status(appsToday = emptyList()))
    }

    @Test
    fun `when every app is over its allowance, the apps are locked`() {
        val allOver = listOf(day(used = 20, allowed = 15), day(used = 30, allowed = 30))

        assertEquals(DashboardStatus.AppsLocked(awayMinutes = 6, challengeLevel = 4), status(appsToday = allOver))
        assertEquals(DashboardStatus.AppsLocked(awayMinutes = null, challengeLevel = 4), status(appsToday = allOver, awayMinutes = null))
    }

    @Test
    fun `an app over its allowance counts only up to it in today's total`() {
        val oneOver = listOf(day(used = 20, allowed = 15), day(used = 10, allowed = 30))

        val on = status(appsToday = oneOver) as DashboardStatus.Active
        assertEquals(25L, on.usedMinutes)
        assertEquals(20L, on.minutesLeft)
        assertEquals(25f / 45f, on.usedFraction, 0.001f)
    }

    @Test
    fun `an app's day tells when it is locked`() {
        assertFalse(day(used = 14, allowed = 15).isLocked)
        assertTrue(day(used = 15, allowed = 15).isLocked)
        assertEquals(1f, day(used = 40, allowed = 15).usedFraction, 0.001f)
    }
}
