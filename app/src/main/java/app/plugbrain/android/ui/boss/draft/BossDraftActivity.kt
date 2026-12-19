package app.plugbrain.android.ui.boss.draft

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import app.plugbrain.android.ui.boss.BossPictures
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The draft, as a screen of its own: picking a boss starts the fight and closes it, with RESULT_OK. */
class BossDraftActivity : ComponentActivity() {
  private val viewModel: BossDraftViewModel by viewModel()
  private val pictures: BossPictures by inject()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PlugBrainTheme {
        val state by viewModel.state.collectAsState()
        val isFightOn by viewModel.isFightOn.collectAsState()
        val version by pictures.changes.collectAsState()
        // A fight on already: nothing to pick.
        LaunchedEffect(isFightOn) { if (isFightOn) finish() }
        val ids = state?.offers?.map { it.offer.boss.id }.orEmpty()
        val loaded by produceState<Map<String, ImageBitmap>>(emptyMap(), ids, version) {
          value = ids.mapNotNull { id -> pictures.load(id)?.let { id to it } }.toMap()
        }
        BossDraftScreen(
          state = state,
          pictures = loaded,
          onDays = viewModel::setDays,
          onPick = { index ->
            viewModel.pick(index) {
              setResult(Activity.RESULT_OK)
              finish()
            }
          },
          onClose = ::finish,
          onWager = viewModel::setWager,
        )
      }
    }
  }

  companion object {
    fun intent(context: Context): Intent = Intent(context, BossDraftActivity::class.java)
  }
}
