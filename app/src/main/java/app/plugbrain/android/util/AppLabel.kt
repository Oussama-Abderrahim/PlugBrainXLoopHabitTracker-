package app.plugbrain.android.util

import android.content.Context
import android.content.pm.PackageManager
import timber.log.Timber

/** The name [packageName] has under its icon, or the package itself once it's gone. */
fun Context.appLabel(packageName: String): String =
  try {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
  } catch (e: PackageManager.NameNotFoundException) {
    Timber.w(e, "No label for $packageName")
    packageName
  }
