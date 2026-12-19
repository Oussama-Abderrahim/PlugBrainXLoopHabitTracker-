package app.plugbrain.android.ui.shop

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The shop, as a screen of its own; each purchase says how it went in a toast. */
class ShopActivity : ComponentActivity() {
  private val viewModel: ShopViewModel by viewModel()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PlugBrainTheme {
        val state by viewModel.state.collectAsState()
        LaunchedEffect(Unit) { viewModel.bought.collect(::tell) }
        ShopScreen(
          state = state,
          onBuyPass = viewModel::buyPass,
          onBuyTreat = viewModel::buyTreat,
          onSaveMenu = viewModel::saveMenu,
          onClose = ::finish,
        )
      }
    }
  }

  private fun tell(event: ShopEvent) {
    val text = when (event) {
      ShopEvent.Failed -> getString(R.string.shop_failed)
      is ShopEvent.Bought -> when (event.pass) {
        null -> getString(R.string.shop_bought_treat, event.name)
        Pass.SHIELD -> getString(R.string.shop_bought_shield)
        Pass.SKIP -> getString(R.string.shop_bought_skip)
        Pass.FREE_NIGHT -> getString(R.string.shop_bought_free_night)
        Pass.DOUBLE_BANK -> getString(R.string.shop_bought_double_bank)
      }
    }
    Toast.makeText(this, text, Toast.LENGTH_LONG).show()
  }

  companion object {
    fun intent(context: Context): Intent = Intent(context, ShopActivity::class.java)
  }
}
