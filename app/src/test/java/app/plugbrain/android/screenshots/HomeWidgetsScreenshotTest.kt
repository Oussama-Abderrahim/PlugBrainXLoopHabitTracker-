package app.plugbrain.android.screenshots

import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.widgets.HabitWidgetState
import app.plugbrain.android.widgets.HealthWidgetState
import app.plugbrain.android.widgets.NeedsYou
import app.plugbrain.android.widgets.WidgetBoss
import app.plugbrain.android.widgets.habitWidgetViews
import app.plugbrain.android.widgets.healthWidgetViews
import app.plugbrain.android.widgets.timeBankWidgetViews
import com.android.resources.NightMode
import org.junit.Rule
import org.junit.Test
import kotlin.math.roundToInt

// A home screen's cells, in dp: about what a 5-column launcher gives on a Pixel 5.
private const val CELL_WIDTH = 76
private const val CELL_HEIGHT = 84
private const val LARGE_FONT_SCALE = 2f

/** The home-screen widgets as the launcher shows them, from the same RemoteViews the app sends it. */
class HomeWidgetsScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val done =
        HabitWidgetState("loop:istighfar", "📿 أستغفر الله العظيم", "#00897B", score = 0.82f, isDone = true, health = HabitHealth.THRIVING)
    private val pending =
        HabitWidgetState("loop:tasbih", "📿 سبحان الله وبحمده", "#5E35B1", score = 0.4f, isDone = false, health = HabitHealth.SLIPPING)

    // Missed: its time of day ended before it was ticked.
    private val fajr = HabitWidgetState("loop:fajr", "الفجر 🕌", "#388E3C", score = 0f, isDone = false, isMissed = true)

    private val needsYou =
        HealthWidgetState(
            done = 7,
            due = 16,
            needsYou =
                listOf(
                    NeedsYou("الورد الأول 📖", HabitHealth.BEHIND),
                    NeedsYou("Walk 30 minutes, outside if it isn't raining", HabitHealth.SLIPPING),
                    NeedsYou("Call family", HabitHealth.STEADY),
                ),
            boss = WidgetBoss("Walter", 70),
            bonusDone = 2,
        )
    private val allDone = HealthWidgetState(done = 16, due = 16, needsYou = emptyList(), needsBoss = true)

    @Test
    fun homeWidgetsTest() {
        // The rule's first render session inflates ImageViews as AppCompat ones, which RemoteViews
        // refuses (a launcher never does that): a fresh session, as the other tests get, doesn't.
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5)
        paparazzi.snapshot(homeScreen(paparazzi.context))
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(fontScale = LARGE_FONT_SCALE))
        paparazzi.snapshot(homeScreen(paparazzi.context), name = "fontScale2")
    }

    @Test
    fun homeWidgetsDarkTest() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(nightMode = NightMode.NIGHT))
        paparazzi.snapshot(homeScreen(paparazzi.context))
    }

    private fun homeScreen(context: Context): View {
        fun px(dp: Int) = (dp * context.resources.displayMetrics.density).roundToInt()
        val screen =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.rgb(0x5C, 0x6B, 0x73))
                setPadding(px(16), px(48), px(16), px(16))
            }
        val habits = LinearLayout(context)
        listOf(done, pending, fajr, null).forEach { state ->
            val widget = habitWidgetViews(context, state).apply(context, habits)
            habits.addView(widget, cell(px(CELL_WIDTH), px(CELL_HEIGHT), px(8)))
        }
        screen.addView(habits)
        val banks = LinearLayout(context)
        // Below zero, owed for a must missed, or a tick by mistake undone once its minutes were spent.
        listOf(25, -5).forEach { minutes ->
            val widget = timeBankWidgetViews(context, minutes).apply(context, banks)
            banks.addView(widget, cell(px(2 * CELL_WIDTH), px(CELL_HEIGHT), px(8)))
        }
        screen.addView(banks)
        val health = LinearLayout(context)
        listOf(needsYou, allDone).forEach { state ->
            val widget = healthWidgetViews(context, state).apply(context, health)
            health.addView(widget, cell(px(2 * CELL_WIDTH), px(2 * CELL_HEIGHT), px(8)))
        }
        screen.addView(health)
        return screen
    }

    private fun cell(
        width: Int,
        height: Int,
        margin: Int,
    ) = LinearLayout.LayoutParams(width, height).apply { setMargins(0, 0, margin, margin) }
}
