package app.plugbrain.android.ui.habitpage

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.plugbrain.android.ui.habits.editor.HabitEditorActivity
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The page of the habit in [intent], with Edit; it closes once the habit is deleted. */
class HabitPageActivity : ComponentActivity() {
  private val viewModel: HabitPageViewModel by viewModel()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val habitId = intent.getStringExtra(EXTRA_HABIT_ID)
    if (habitId == null) {
      finish()
      return
    }
    viewModel.load(habitId)
    setContent {
      PlugBrainTheme {
        val page by viewModel.page.collectAsState()
        LaunchedEffect(page) { if (page == HabitPage.Gone) finish() }
        HabitPageScreen(
          report = (page as? HabitPage.Shown)?.report,
          onEdit = { startActivity(HabitEditorActivity.intent(this, habitId)) },
          onClose = ::finish,
        )
      }
    }
  }

  companion object {
    private const val EXTRA_HABIT_ID = "app.plugbrain.android.extra.HABIT_ID"

    fun intent(context: Context, habitId: String): Intent =
      Intent(context, HabitPageActivity::class.java).putExtra(EXTRA_HABIT_ID, habitId)
  }
}
