package app.plugbrain.android.blocking

/**
 * Tells when the user opens a distractive app, as opposed to moving between screens of an
 * app already in the foreground. Window events from [ignoredPackages] (PlugBrain's own
 * challenge screen, the system UI, the keyboard) don't change the foreground app, so
 * solving a challenge or pulling down the notification shade doesn't count as a new open.
 */
class AppOpenDetector(private val ignoredPackages: () -> Set<String>) {
  /** The app the user is in, as far as window events tell; ignored packages don't change it. */
  var foregroundPackage: String? = null
    private set

  fun isAppOpening(packageName: String, distractiveApps: Set<String>): Boolean {
    if (packageName in ignoredPackages()) return false
    val previous = foregroundPackage
    foregroundPackage = packageName
    return packageName in distractiveApps && packageName != previous
  }
}
