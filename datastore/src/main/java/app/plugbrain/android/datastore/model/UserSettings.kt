package app.plugbrain.android.datastore.model

data class UserSettings(
  val distractiveApps: Set<String> = emptySet(),
)
