package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.boss.Shop
import app.plugbrain.android.ui.boss.BossPage
import app.plugbrain.android.ui.boss.BossScreen
import app.plugbrain.android.ui.boss.LocalAppName
import app.plugbrain.android.ui.boss.draft.BossDraftScreen
import app.plugbrain.android.ui.challenges.compose.ClosedAppScreen
import app.plugbrain.android.ui.challenges.compose.NoBossScreen
import app.plugbrain.android.ui.shop.MenuEditor
import app.plugbrain.android.ui.shop.ShopScreen
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.ui.trophies.Trophies
import app.plugbrain.android.ui.trophies.TrophiesScreen
import org.junit.Rule
import org.junit.Test

/** The boss fights: the draft, the fight's page, and the gate between fights. */
class BossScreensScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    @Test
    fun bossDraftTest() {
        paparazzi.snapshotWithLargeFont { theme { BossDraftScreen(BossSamples.draft, emptyMap(), { _, _ -> }, {}, {}) } }
    }

    @Test
    fun bossDraftDarkTest() {
        paparazzi.snapshot { theme(dark = true) { BossDraftScreen(BossSamples.draft, emptyMap(), { _, _ -> }, {}, {}) } }
    }

    @Test
    fun bossPageTest() {
        paparazzi.snapshotWithLargeFont { theme { BossScreen(BossSamples.page, null, {}, {}, {}) } }
    }

    @Test
    fun bossPageDarkTest() {
        paparazzi.snapshot { theme(dark = true) { BossScreen(BossSamples.page, null, {}, {}, {}) } }
    }

    @Test
    fun bossPageBetweenTest() {
        paparazzi.snapshot { theme { BossScreen(BossPage(BossSamples.between, BossSamples.names), null, {}, {}, {}) } }
    }

    @Test
    fun noBossGateTest() {
        paparazzi.snapshotWithLargeFont { theme { NoBossScreen({}, {}, {}) } }
    }

    @Test
    fun noBossGateDarkTest() {
        paparazzi.snapshot { theme(dark = true) { NoBossScreen({}, {}, {}) } }
    }

    @Test
    fun closedAppGateTest() {
        paparazzi.snapshotWithLargeFont { theme { ClosedAppScreen({}) } }
    }

    @Test
    fun closedAppGateDarkTest() {
        paparazzi.snapshot { theme(dark = true) { ClosedAppScreen({}) } }
    }

    @Test
    fun trophiesTest() {
        paparazzi.snapshotWithLargeFont { theme { TrophiesScreen(BossSamples.trophies, emptyMap(), {}) } }
    }

    @Test
    fun trophiesDarkTest() {
        paparazzi.snapshot { theme(dark = true) { TrophiesScreen(BossSamples.trophies, emptyMap(), {}) } }
    }

    @Test
    fun noTrophiesTest() {
        paparazzi.snapshot { theme { TrophiesScreen(Trophies(emptyList()), emptyMap(), {}) } }
    }

    @Test
    fun shopTest() {
        paparazzi.snapshotWithLargeFont { theme { ShopScreen(BossSamples.shop, { _, _ -> }, {}, {}, {}) } }
    }

    @Test
    fun shopDarkTest() {
        paparazzi.snapshot { theme(dark = true) { ShopScreen(BossSamples.shop, { _, _ -> }, {}, {}, {}) } }
    }

    @Test
    fun shopClosedTest() {
        paparazzi.snapshot { theme { ShopScreen(BossSamples.closedShop, { _, _ -> }, {}, {}, {}) } }
    }

    @Test
    fun shopMenuEditorTest() {
        paparazzi.snapshot { theme { MenuEditor(Shop.FIRST_MENU.take(4), {}, {}) } }
    }

    // Inspection mode skips the gate's entrance animation, as Paparazzi doesn't turn it on.
    @Composable
    private fun theme(
        dark: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        CompositionLocalProvider(LocalInspectionMode provides true, LocalAppName provides { BossSamples.appNames[it] ?: it }) {
            PlugBrainTheme(dynamicColor = false, darkTheme = dark, content = content)
        }
    }
}
