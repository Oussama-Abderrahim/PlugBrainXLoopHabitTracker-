package app.plugbrain.android.ui.reminders

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import app.plugbrain.android.ui.permissions.openNotificationSettings

/**
 * The Reminders sheet while [isShowing], and Android's permission to notify, asked for when
 * reminders are turned on. It stays in place with the sheet closed, as the permission's answer comes
 * back after it closed. Once refused for good, or turned off in Android's settings, it opens them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersHost(
  viewModel: RemindersViewModel,
  isShowing: Boolean,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val state by viewModel.state.collectAsState()
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) viewModel.allowed() else context.openNotificationSettings()
  }
  val askToNotify = {
    val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    if (needsPermission) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else context.openNotificationSettings()
  }
  val current = state
  if (isShowing && current != null) {
    RemindersSheet(
      state = current,
      onSave = { settings, unmuted ->
        viewModel.save(settings, unmuted)
        if (settings.isOn && !current.canNotify) askToNotify()
        onDismiss()
      },
      onAllow = askToNotify,
      onDismiss = onDismiss,
    )
  }
}
