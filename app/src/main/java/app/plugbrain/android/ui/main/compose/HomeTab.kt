package app.plugbrain.android.ui.main.compose

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Today
import androidx.compose.ui.graphics.vector.ImageVector
import app.plugbrain.android.R

/** The main screen's tabs: the daily limits dashboard, and the habit tracker from Loop. */
enum class HomeTab(
  @StringRes val label: Int,
  val icon: ImageVector,
) {
  Today(R.string.tab_today, Icons.Rounded.Today),
  Habits(R.string.tab_habits, Icons.Rounded.TaskAlt),
  Limits(R.string.tab_limits, Icons.Rounded.HourglassBottom),
}
