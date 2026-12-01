package app.plugbrain.android.ui.habits.editor

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Adds a habit, or edits or deletes the one in [intent]. */
class HabitEditorActivity : ComponentActivity() {
  private val viewModel: HabitEditorViewModel by viewModel()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    viewModel.load(intent.getStringExtra(EXTRA_HABIT_ID))
    setContent {
      PlugBrainTheme {
        val form by viewModel.form.collectAsState()
        val tags by viewModel.tags.collectAsState()
        HabitEditorScreen(
          form = form,
          tags = tags,
          onChange = viewModel::edit,
          onSave = { viewModel.save(::finish) },
          onDelete = { viewModel.delete(::finish) },
          onClose = ::finish,
        )
      }
    }
  }

  companion object {
    private const val EXTRA_HABIT_ID = "app.plugbrain.android.extra.HABIT_ID"

    /** Opens the editor on [habitId], or on a new habit when it's null. */
    fun intent(context: Context, habitId: String?): Intent =
      Intent(context, HabitEditorActivity::class.java).putExtra(EXTRA_HABIT_ID, habitId)
  }
}
