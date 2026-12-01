package app.plugbrain.android.ui.about

/** Pages outside the app that the About sheet links to. */
enum class AboutLink(val url: String) {
  SourceCode("https://github.com/Oussama-Abderrahim/PlugBrainXLoopHabitTracker-"),
  ReportBug("https://github.com/Oussama-Abderrahim/PlugBrainXLoopHabitTracker-/issues"),

  /** PlugBrain, the app this one is built on. */
  Original("https://github.com/msbelaid/PlugBrain"),
}
