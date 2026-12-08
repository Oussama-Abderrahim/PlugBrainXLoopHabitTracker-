package app.plugbrain.android.watch

import android.content.Context
import android.widget.Toast
import app.plugbrain.android.R
import app.plugbrain.android.repository.AppLimitsRepository
import app.plugbrain.android.util.appLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Use past an app's allowance that the gate didn't stop, as when Android held the service back, is
 * charged once seen: from the time bank, below zero if it's short, the same day. The gate charges
 * its app as it comes up; this charges every app as Brain Enforcer opens, and says so.
 */
class OverdueCharges(private val context: Context, private val appLimits: AppLimitsRepository) {
  /** Charges every blocked app's overdue, with a toast naming each app charged. */
  suspend fun settle() {
    val charged = try {
      withContext(Dispatchers.IO) { appLimits.chargeAllOverdue() }
    } catch (e: SecurityException) {
      // Usage access was taken away: nothing to measure, and the dashboard asks for it back.
      Timber.w(e, "No usage access to charge overdue minutes")
      emptyMap()
    }
    if (charged.isNotEmpty()) {
      val text = charged.entries.joinToString("\n") { (app, minutes) -> context.overdueChargedText(app, minutes) }
      Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    }
  }
}

/** "YouTube went 18 minutes past its limit. They're taken from the time bank." */
fun Context.overdueChargedText(packageName: String, minutes: Int): String =
  resources.getQuantityString(R.plurals.overdue_charged, minutes, appLabel(packageName), minutes)
