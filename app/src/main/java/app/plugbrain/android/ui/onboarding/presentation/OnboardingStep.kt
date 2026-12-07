package app.plugbrain.android.ui.onboarding.presentation

/** The onboarding steps in order. Welcome isn't counted in the progress bar. */
enum class OnboardingStep {
  Welcome,
  Permissions,
  Apps,
  ;

  /** Position in the progress bar, from 1 for the first step after Welcome. */
  val progress: Int get() = ordinal

  fun next(): OnboardingStep? = entries.getOrNull(ordinal + 1)

  fun previous(): OnboardingStep? = entries.getOrNull(ordinal - 1)

  companion object {
    val progressSteps: Int = entries.size - 1
  }
}
