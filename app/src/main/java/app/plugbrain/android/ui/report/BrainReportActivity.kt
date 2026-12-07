package app.plugbrain.android.ui.report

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

/** The Brain report, opened from the Brain card. */
class BrainReportActivity : ComponentActivity() {
  private val viewModel: BrainReportViewModel by viewModel()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PlugBrainTheme {
        val state by viewModel.state.collectAsState()
        BrainReportScreen(
          state = state,
          onSpan = viewModel::show,
          onPrevious = viewModel::previous,
          onNext = viewModel::next,
          onClose = ::finish,
        )
      }
    }
  }

  companion object {
    fun intent(context: Context): Intent = Intent(context, BrainReportActivity::class.java)
  }
}
