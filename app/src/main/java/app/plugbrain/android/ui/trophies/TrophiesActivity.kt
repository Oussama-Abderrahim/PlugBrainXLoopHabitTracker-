package app.plugbrain.android.ui.trophies

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import app.plugbrain.android.ui.boss.BossPictures
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The trophy wall, as a screen of its own. */
class TrophiesActivity : ComponentActivity() {
  private val viewModel: TrophiesViewModel by viewModel()
  private val pictures: BossPictures by inject()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PlugBrainTheme {
        val trophies by viewModel.trophies.collectAsState()
        val version by pictures.changes.collectAsState()
        val ids = trophies?.wins?.map { it.bossId }?.distinct().orEmpty()
        val loaded by produceState<Map<String, ImageBitmap>>(emptyMap(), ids, version) {
          value = ids.mapNotNull { id -> pictures.load(id)?.let { id to it } }.toMap()
        }
        TrophiesScreen(trophies = trophies, pictures = loaded, onClose = ::finish)
      }
    }
  }

  companion object {
    fun intent(context: Context): Intent = Intent(context, TrophiesActivity::class.java)
  }
}
