package app.plugbrain.android.watch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.plugbrain.android.widgets.runAsync
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * The watch's own alarm, and the phone or the app starting again, when Android may leave the
 * blocking service stopped: then it looks a moment later, once the service had the time to start.
 * Starting the app here also sets the reminders' and the widgets' alarms again, which a restart drops.
 */
class BlockingWatchReceiver :
  BroadcastReceiver(),
  KoinComponent {
  private val watch: BlockingWatch by inject()

  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      ACTION_LOOK -> runAsync { watch.look() }
      Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> watch.lookSoon()
    }
  }

  companion object {
    private const val ACTION_LOOK = "app.plugbrain.android.watch.LOOK"

    fun look(context: Context): Intent = Intent(context, BlockingWatchReceiver::class.java).setAction(ACTION_LOOK)
  }
}
