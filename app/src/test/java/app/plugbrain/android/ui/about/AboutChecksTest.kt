package app.plugbrain.android.ui.about

import app.plugbrain.android.repository.model.PermissionsState
import org.junit.Assert.assertEquals
import org.junit.Test

class AboutChecksTest {
    private val allFine =
        PermissionsState(
            accessibilityPermission = true,
            usageStatsPermission = true,
            batteryOptimizationExemption = true,
            systemAlertWindow = true,
        )

    @Test
    fun everythingAllowedIsFineAndTheXiaomiRowStaysHidden() {
        val checks = aboutChecks(allFine)

        assertEquals(
            listOf(AboutCheck.Blocking, AboutCheck.UsageAccess, AboutCheck.Overlay, AboutCheck.Notifications, AboutCheck.Battery),
            checks.map { it.first },
        )
        assertEquals(true, checks.all { it.second })
    }

    @Test
    fun aServiceTurnedOnButNotRunningNeedsFixing() {
        val checks = aboutChecks(allFine.copy(accessibilityRunning = false)).toMap()

        assertEquals(false, checks[AboutCheck.Blocking])
    }

    @Test
    fun aXiaomiBlockingTheGateShowsItsRow() {
        val checks = aboutChecks(allFine.copy(backgroundPopups = false, notifications = false)).toMap()

        assertEquals(false, checks[AboutCheck.BackgroundPopups])
        assertEquals(false, checks[AboutCheck.Notifications])
    }
}
