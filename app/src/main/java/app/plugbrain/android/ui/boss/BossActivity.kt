package app.plugbrain.android.ui.boss

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.lifecycleScope
import app.plugbrain.android.R
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.ui.boss.draft.BossDraftActivity
import app.plugbrain.android.ui.shop.ShopActivity
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.ui.trophies.TrophiesActivity
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The fight's page, and where a boss gets its picture from the gallery. */
class BossActivity : ComponentActivity() {
  private val viewModel: BossViewModel by viewModel()
  private val pictures: BossPictures by inject()

  // The boss whose picture is being picked.
  private var picking: String? = null

  private val pickPicture = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    val bossId = picking
    if (uri != null && bossId != null) {
      lifecycleScope.launch {
        if (!pictures.save(bossId, uri)) Toast.makeText(this@BossActivity, R.string.boss_picture_failed, Toast.LENGTH_LONG).show()
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PlugBrainTheme {
        val page by viewModel.page.collectAsState()
        val version by pictures.changes.collectAsState()
        val bossId = (page?.status as? BossStatus.Fighting)?.state?.fight?.bossId
        val picture by produceState<ImageBitmap?>(null, bossId, version) { value = bossId?.let { pictures.load(it) } }
        BossScreen(
          page = page,
          picture = picture,
          onPickPicture = {
            picking = bossId
            pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          onShop = { startActivity(ShopActivity.intent(this)) },
          onTrophies = { startActivity(TrophiesActivity.intent(this)) },
          onPickBoss = {
            startActivity(BossDraftActivity.intent(this))
            finish()
          },
          onClose = ::finish,
        )
      }
    }
  }

  companion object {
    fun intent(context: Context): Intent = Intent(context, BossActivity::class.java)
  }
}
