package app.plugbrain.android.ui.habits

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.plugbrain.android.R
import app.plugbrain.android.ui.habitpage.HabitPageActivity
import app.plugbrain.android.ui.habits.editor.HabitEditorActivity
import app.plugbrain.android.ui.habits.presentation.HabitsViewModel
import app.plugbrain.android.ui.theme.PlugBrainTheme
import java.io.IOException
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * The habits' past days, Loop style, from the Habits tab: earlier days to mark done or not, a new
 * habit, and Loop's export to import.
 */
class HabitHistoryActivity : ComponentActivity() {
  private val viewModel: HabitsViewModel by viewModel()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PlugBrainTheme {
        val state by viewModel.state.collectAsState()
        val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
          if (uri != null) {
            viewModel.import(
              open = { contentResolver.openInputStream(uri) ?: throw IOException("Can't open $uri") },
              onResult = ::showImportResult,
            )
          }
        }
        HabitsScreen(
          state = state,
          onToggle = viewModel::toggle,
          onImportClick = { importLauncher.launch(ZIP_TYPES) },
          onAddClick = { startActivity(HabitEditorActivity.intent(this, habitId = null)) },
          onOpenClick = { habitId -> startActivity(HabitPageActivity.intent(this, habitId)) },
          onClose = ::finish,
        )
      }
    }
  }

  private fun showImportResult(habitCount: Int?) {
    val message = if (habitCount == null) {
      getString(R.string.habits_import_failed)
    } else {
      resources.getQuantityString(R.plurals.habits_imported, habitCount, habitCount)
    }
    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
  }

  companion object {
    // Loop's export is a zip; some file managers only know it as plain bytes.
    private val ZIP_TYPES = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

    fun intent(context: Context): Intent = Intent(context, HabitHistoryActivity::class.java)
  }
}
