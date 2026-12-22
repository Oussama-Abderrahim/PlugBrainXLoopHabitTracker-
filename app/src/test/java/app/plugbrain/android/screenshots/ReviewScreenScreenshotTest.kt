package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.ui.review.FixMade
import app.plugbrain.android.ui.review.ReviewScreen
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test

/** The Thursday review, worked out by the review's own rules from the made-up samples ([ReportSamples.review]). */
class ReviewScreenScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val review = ReportSamples.review

    @Test
    fun reviewTest() {
        paparazzi.snapshotWithLargeFont { screen() }
    }

    @Test
    fun reviewDarkTest() {
        paparazzi.snapshot { screen(darkTheme = true) }
    }

    @Test
    fun reviewFixMadeTest() {
        val rescue = review.rescue!!
        paparazzi.snapshot { screen(made = FixMade(rescue.habitId, rescue.name, rescue.fix!!)) }
    }

    @Composable
    private fun screen(
        darkTheme: Boolean = false,
        made: FixMade? = null,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            ReviewScreen(review = review, made = made, onFix = { _, _, _ -> }, onOpenHabit = {}, onClose = {})
        }
    }
}
