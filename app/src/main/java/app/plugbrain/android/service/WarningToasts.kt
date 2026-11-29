package app.plugbrain.android.service

import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import app.plugbrain.android.R
import app.plugbrain.android.blocking.Warning
import app.plugbrain.android.util.formatDuration
import kotlin.time.Duration.Companion.minutes
import timber.log.Timber

/** Shows usage warnings over the app in use, Digital Wellbeing style: "YouTube: 5 minutes left". */
class WarningToasts(private val context: Context) {
  fun show(warning: Warning) {
    val app = appLabel(warning.packageName)
    val text = when (warning) {
      is Warning.MinutesLeft -> {
        val minutes = warning.minutes.toInt()
        context.resources.getQuantityString(R.plurals.usage_warning_minutes_left, minutes, app, minutes)
      }
      is Warning.MinutesUsed ->
        context.getString(R.string.usage_warning_time_used, app, context.formatDuration(warning.minutes.minutes))
    }
    Timber.tag(TAG).i("Warning: $text")
    Toast.makeText(context, text, Toast.LENGTH_LONG).show()
  }

  private fun appLabel(packageName: String): String {
    val packageManager = context.packageManager
    return try {
      packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
      Timber.tag(TAG).w(e, "No label for $packageName")
      packageName
    }
  }
}
