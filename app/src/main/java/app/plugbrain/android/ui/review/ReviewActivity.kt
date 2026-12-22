package app.plugbrain.android.ui.review

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.plugbrain.android.ui.habitpage.HabitPageActivity
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The weekly review, as a screen of its own, from Today, the records or its notification. */
class ReviewActivity : ComponentActivity() {
  private val viewModel: ReviewViewModel by viewModel()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    viewModel.load(intent.getLongExtra(EXTRA_THURSDAY, NO_DAY).takeIf { it != NO_DAY })
    setContent {
      PlugBrainTheme {
        val review by viewModel.review.collectAsState()
        val made by viewModel.made.collectAsState()
        ReviewScreen(
          review = review,
          made = made,
          onFix = viewModel::apply,
          onOpenHabit = { startActivity(HabitPageActivity.intent(this, it)) },
          onClose = ::finish,
        )
      }
    }
  }

  companion object {
    private const val EXTRA_THURSDAY = "app.plugbrain.android.extra.THURSDAY"
    private const val NO_DAY = Long.MIN_VALUE

    /** The review of the week up to [thursday], or the latest. */
    fun intent(context: Context, thursday: Long? = null): Intent =
      Intent(context, ReviewActivity::class.java).apply { thursday?.let { putExtra(EXTRA_THURSDAY, it) } }
  }
}
