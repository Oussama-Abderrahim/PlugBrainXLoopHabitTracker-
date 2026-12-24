package app.plugbrain.android.ui.main

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.plugbrain.android.BuildConfig
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.reminders.logReminderOpened
import app.plugbrain.android.repository.BossRepository
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.repository.ReviewRepository
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.ui.about.AboutSheet
import app.plugbrain.android.ui.about.openSettingsFor
import app.plugbrain.android.ui.applimits.AppLimitSheet
import app.plugbrain.android.ui.away.AwaySheet
import app.plugbrain.android.ui.away.AwayViewModel
import app.plugbrain.android.ui.boss.BossActivity
import app.plugbrain.android.ui.boss.BossPictures
import app.plugbrain.android.ui.boss.draft.BossDraftActivity
import app.plugbrain.android.ui.challenges.ChallengeActivity
import app.plugbrain.android.ui.data.DataSheet
import app.plugbrain.android.ui.data.DataState
import app.plugbrain.android.ui.data.DataViewModel
import app.plugbrain.android.ui.data.dataSummaryText
import app.plugbrain.android.ui.daystart.DayStartSheet
import app.plugbrain.android.ui.habitpage.HabitPageActivity
import app.plugbrain.android.ui.habits.HabitHistoryActivity
import app.plugbrain.android.ui.habits.editor.HabitEditorActivity
import app.plugbrain.android.ui.habits.presentation.HabitsViewModel
import app.plugbrain.android.ui.main.compose.HomeTab
import app.plugbrain.android.ui.main.compose.HomeTabs
import app.plugbrain.android.ui.main.compose.MainScreen
import app.plugbrain.android.ui.main.presentation.MainScreenViewModel
import app.plugbrain.android.ui.main.presentation.RequiredPermission
import app.plugbrain.android.ui.onboarding.OnboardingActivity
import app.plugbrain.android.ui.onboarding.OnboardingPermission
import app.plugbrain.android.ui.onboarding.PermissionExplainerSheet
import app.plugbrain.android.ui.permissions.openAccessibilitySettings
import app.plugbrain.android.ui.permissions.openBatteryOptimizationSettings
import app.plugbrain.android.ui.permissions.openOverlaySettings
import app.plugbrain.android.ui.permissions.openUsageAccessSettings
import app.plugbrain.android.ui.permissions.openXiaomiPermissionSettings
import app.plugbrain.android.ui.reminders.RemindersHost
import app.plugbrain.android.ui.reminders.RemindersViewModel
import app.plugbrain.android.ui.reminders.remindersSummaryText
import app.plugbrain.android.ui.report.BrainReportActivity
import app.plugbrain.android.ui.review.ReviewActivity
import app.plugbrain.android.ui.selectapps.AppsSelectionActivity
import app.plugbrain.android.ui.shop.ShopActivity
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.ui.today.QuickShop
import app.plugbrain.android.ui.today.TodayHabitsScreen
import app.plugbrain.android.ui.today.TodayScreen
import app.plugbrain.android.ui.today.gameMessage
import app.plugbrain.android.ui.trophies.TrophiesActivity
import app.plugbrain.android.watch.BlockingWatch
import app.plugbrain.android.watch.OverdueCharges
import java.io.IOException
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import timber.log.Timber

class MainActivity : ComponentActivity() {
  private val mainScreenViewModel: MainScreenViewModel by viewModel()
  private val habitsViewModel: HabitsViewModel by viewModel()
  private val dataViewModel: DataViewModel by viewModel()
  private val remindersViewModel: RemindersViewModel by viewModel()
  private val awayViewModel: AwayViewModel by viewModel()
  private val journal: Journal by inject()
  private val watch: BlockingWatch by inject()
  private val overdueCharges: OverdueCharges by inject()
  private val bosses: BossRepository by inject()
  private val reviews: ReviewRepository by inject()
  private val pictures: BossPictures by inject()

  // The picture of the boss fought, if the player gave it one.
  private val bossPicture: @Composable () -> ImageBitmap? = {
    val bossId = (habitsViewModel.boss.collectAsState().value as? BossStatus.Fighting)?.state?.fight?.bossId
    val version by pictures.changes.collectAsState()
    produceState<ImageBitmap?>(null, bossId, version) { value = bossId?.let { pictures.load(it) } }.value
  }

  // Set once we know onboarding is done; until then nothing is shown or refreshed.
  private var isReady = false

  // The tab a reminder asked for, until it's shown.
  private val askedTab = mutableStateOf<HomeTab?>(null)

  override fun onResume() {
    super.onResume()
    if (isReady) {
      mainScreenViewModel.refresh()
      dataViewModel.refresh()
      remindersViewModel.refresh()
      habitsViewModel.settleMisses()
      lifecycleScope.launch { watch.look() }
      // A fight over since the app was last open ends now, and says how it went.
      lifecycleScope.launch {
        bosses.settle().forEach { Toast.makeText(this@MainActivity, gameMessage(resources, it), Toast.LENGTH_LONG).show() }
      }
      // Use the gate missed while blocking was held back is charged now, the same day.
      lifecycleScope.launch { overdueCharges.settle() }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    // Once: a rotation creates the activity again with the same intent.
    if (savedInstanceState == null) {
      journal.logReminderOpened(intent, lifecycleScope)
      if (intent?.getStringExtra(EXTRA_TAB) == TAB_HABITS) askedTab.value = HomeTab.Habits
    }
    lifecycleScope.launch {
      if (mainScreenViewModel.needsOnboarding()) {
        startActivity(Intent(this@MainActivity, OnboardingActivity::class.java))
        finish()
        return@launch
      }
      showMainScreen()
    }
  }

  // A reminder tapped while the app is open.
  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    journal.logReminderOpened(intent, lifecycleScope)
    if (intent.getStringExtra(EXTRA_TAB) == TAB_HABITS) askedTab.value = HomeTab.Habits
  }

  private fun showMainScreen() {
    isReady = true
    setContent {
      PlugBrainTheme {
        Home()
      }
    }
    mainScreenViewModel.refresh()
    dataViewModel.refresh()
    // What a tick won, as a toast: a full row, a perfect day, a boss beaten, a new level.
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        habitsViewModel.won.collect { Toast.makeText(this@MainActivity, gameMessage(resources, it), Toast.LENGTH_SHORT).show() }
      }
    }
    // Days away refused: too far back, or too many.
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) { awayViewModel.refused.collect { showToast(R.string.away_refused) } }
    }
    // What the quick shop did for a miss.
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        habitsViewModel.saved.collect { (pass, bought) ->
          val message = when {
            !bought -> R.string.quick_shop_failed
            pass == Pass.SKIP -> R.string.quick_shop_saved_skip
            else -> R.string.quick_shop_saved_shield
          }
          showToast(message)
        }
      }
    }
  }

  /** Three tabs: today in the game, today's habits, and the limits. */
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  private fun Home() {
    var tab by rememberSaveable { mutableStateOf(HomeTab.Today) }
    var explainedPermission by rememberSaveable { mutableStateOf<RequiredPermission?>(null) }
    var isShowingAway by rememberSaveable { mutableStateOf(false) }
    val onAway = { isShowingAway = true }
    askedTab.value?.let { asked ->
      LaunchedEffect(asked) {
        tab = asked
        askedTab.value = null
      }
    }
    HomeTabs(selected = tab, onSelect = { tab = it }) {
      when (tab) {
        HomeTab.Today -> Today(onTurnBackOn = { explainedPermission = it }, onHabits = { tab = HomeTab.Habits }, onAway = onAway)
        HomeTab.Habits -> Habits(onAway = onAway)
        HomeTab.Limits -> Dashboard(onTurnBackOn = { explainedPermission = it })
      }
    }

    if (isShowingAway) {
      AwaySheet(
        stretches = awayViewModel.stretches.collectAsState().value,
        today = awayViewModel.today(),
        onSet = awayViewModel::set,
        onRemove = awayViewModel::remove,
        onBack = {
          awayViewModel.back()
          isShowingAway = false
        },
        onDismiss = { isShowingAway = false },
      )
    }

    // The same sheet as onboarding: where to find PlugBrain, then the system settings screen.
    explainedPermission?.let { permission ->
      PermissionExplainerSheet(
        permission = permission.toOnboardingPermission(),
        onContinue = {
          explainedPermission = null
          when (permission) {
            RequiredPermission.Accessibility, RequiredPermission.AccessibilityStopped -> openAccessibilitySettings()
            RequiredPermission.UsageAccess -> openUsageAccessSettings()
            RequiredPermission.Overlay -> openOverlaySettings()
          }
        },
        onDismiss = { explainedPermission = null },
      )
    }
  }

  @Composable
  private fun Today(onTurnBackOn: (RequiredPermission) -> Unit, onHabits: () -> Unit, onAway: () -> Unit) {
    val state by mainScreenViewModel.mainScreenState.collectAsState()
    val habits by habitsViewModel.today.collectAsState()
    TodayScreen(
      state = state,
      habits = habits,
      boss = habitsViewModel.boss.collectAsState().value,
      bossPicture = bossPicture(),
      onBossClick = { startActivity(BossActivity.intent(this)) },
      onPickBoss = { startActivity(BossDraftActivity.intent(this)) },
      onShopClick = { startActivity(ShopActivity.intent(this)) },
      onTrophiesClick = { startActivity(TrophiesActivity.intent(this)) },
      onReportClick = { startActivity(BrainReportActivity.intent(this)) },
      onHabitsClick = onHabits,
      isReviewReady = reviews.fresh.collectAsState(null).value != null,
      onReviewClick = { startActivity(ReviewActivity.intent(this)) },
      onAddRamadanPack = habitsViewModel::addRamadanPack,
      onShiftRamadan = habitsViewModel::shiftRamadan,
      onAway = onAway,
      onBack = awayViewModel::back,
      // The gate's screen without an app: habits done there only fill the time bank.
      onEarnTimeClick = { navigateTo(ChallengeActivity::class.java) },
      onAppsClick = { navigateTo(AppsSelectionActivity::class.java) },
      onTurnBackOn = onTurnBackOn,
      onBatteryOptimizationClick = { openBatteryOptimizationSettings() },
      onBackgroundPopupsClick = { openXiaomiPermissionSettings() },
    )
  }

  @Composable
  private fun Habits(onAway: () -> Unit) {
    val habits by habitsViewModel.today.collectAsState()
    val state by mainScreenViewModel.mainScreenState.collectAsState()
    val boss by habitsViewModel.boss.collectAsState()
    TodayHabitsScreen(
      habits = habits,
      onToggle = habitsViewModel::flipToday,
      onOpen = { habitId -> startActivity(HabitPageActivity.intent(this, habitId)) },
      onPastDays = { startActivity(HabitHistoryActivity.intent(this)) },
      onNewHabit = { startActivity(HabitEditorActivity.intent(this, habitId = null)) },
      quickShop = boss?.let { QuickShop(coins = it.coins, bankMinutes = state?.bankedMinutes ?: 0) },
      onSave = habitsViewModel::save,
      onAway = onAway,
      onBack = awayViewModel::back,
    )
  }

  /** The dashboard and the sheets it opens. */
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  private fun Dashboard(onTurnBackOn: (RequiredPermission) -> Unit) {
    val state by mainScreenViewModel.mainScreenState.collectAsState()
    // The package of the app whose limits are being edited.
    var editingLimitsOf by rememberSaveable { mutableStateOf<String?>(null) }
    var isEditingDayStart by rememberSaveable { mutableStateOf(false) }
    var isShowingAbout by rememberSaveable { mutableStateOf(false) }
    var isShowingData by rememberSaveable { mutableStateOf(false) }
    var isShowingReminders by rememberSaveable { mutableStateOf(false) }
    val data by dataViewModel.state.collectAsState()
    val reminders by remindersViewModel.state.collectAsState()
    MainScreen(
      state = state,
      onAppsClick = { navigateTo(AppsSelectionActivity::class.java) },
      onAppLimitClick = { editingLimitsOf = it.app.packageName },
      // Like onboarding: the system dialog explains itself, so no sheet first.
      onBatteryOptimizationClick = { openBatteryOptimizationSettings() },
      onBackgroundPopupsClick = { openXiaomiPermissionSettings() },
      // The gate's screen without an app: habits done there only fill the time bank.
      onEarnTimeClick = { navigateTo(ChallengeActivity::class.java) },
      onTurnBackOn = onTurnBackOn,
      onAboutClick = { isShowingAbout = true },
      onDayStartClick = { isEditingDayStart = true },
      dataSummary = dataSummaryText(data),
      onDataClick = { isShowingData = true },
      remindersSummary = remindersSummaryText(reminders),
      onRemindersClick = { isShowingReminders = true },
      onPickBoss = { startActivity(BossDraftActivity.intent(this)) },
    )

    RemindersHost(remindersViewModel, isShowing = isShowingReminders, onDismiss = { isShowingReminders = false })

    if (isShowingData) DataSheet(data ?: DataState(), onDismiss = { isShowingData = false })

    val dayStart = state?.let { it.nextDayStart ?: it.dayStart }
    if (isEditingDayStart && dayStart != null) {
      DayStartSheet(
        dayStart = dayStart,
        onSave = {
          mainScreenViewModel.updateDayStart(it)
          isEditingDayStart = false
        },
        onDismiss = { isEditingDayStart = false },
      )
    }

    if (isShowingAbout) {
      AboutSheet(
        versionName = BuildConfig.VERSION_NAME,
        permissions = state?.permissions ?: PermissionsState(),
        onCheckClick = { openSettingsFor(it) },
        onOriginalClick = { openLink(ORIGINAL_URL) },
        onDismiss = { isShowingAbout = false },
      )
    }

    val editedDay = state?.appsToday?.firstOrNull { it.app.packageName == editingLimitsOf }
    if (editedDay != null) {
      AppLimitSheet(
        appName = editedDay.app.name,
        limit = editedDay.limit,
        nextLimit = editedDay.nextLimit,
        onSave = {
          mainScreenViewModel.updateAppLimit(editedDay.app.packageName, it)
          editingLimitsOf = null
        },
        onDismiss = { editingLimitsOf = null },
      )
    }
  }

  /** The journal, its export and the daily backup, with the system's file and folder pickers. */
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  private fun DataSheet(state: DataState, onDismiss: () -> Unit) {
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ZIP_TYPES.first())) { uri ->
      if (uri != null) {
        dataViewModel.export(
          open = { contentResolver.openOutputStream(uri) ?: throw IOException("Can't open $uri") },
          onDone = { showToast(if (it) R.string.data_exported else R.string.data_export_failed) },
        )
      }
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        dataViewModel.chooseBackupFolder(uri) { showToast(if (it) R.string.data_backup_written else R.string.data_backup_failed) }
      }
    }
    DataSheet(
      state = state,
      onExport = { exportLauncher.launch(dataViewModel.exportName()) },
      onChooseFolder = { folderLauncher.launch(null) },
      onTurnOffBackup = dataViewModel::turnOffBackup,
      onDismiss = onDismiss,
    )
  }

  private fun showToast(message: Int) {
    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
  }

  private fun navigateTo(activity: Class<*>) {
    startActivity(Intent(this, activity))
  }

  // Some devices, like kiosk or work profiles, have no browser to open the link in.
  private fun openLink(url: String) {
    try {
      startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (e: ActivityNotFoundException) {
      Timber.w(e, "No app to open %s", url)
    }
  }

  companion object {
    /** The tab to open on, from a reminder: [TAB_HABITS]. */
    const val EXTRA_TAB = "app.plugbrain.android.TAB"
    const val TAB_HABITS = "habits"
  }
}

/** PlugBrain, by msbelaid: the app this one is built on. */
private const val ORIGINAL_URL = "https://github.com/msbelaid/PlugBrain"

// Loop's export is a zip; some file managers only know it as plain bytes.
private val ZIP_TYPES = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

private fun RequiredPermission.toOnboardingPermission() = when (this) {
  RequiredPermission.Accessibility, RequiredPermission.AccessibilityStopped -> OnboardingPermission.Accessibility
  RequiredPermission.UsageAccess -> OnboardingPermission.UsageAccess
  RequiredPermission.Overlay -> OnboardingPermission.Overlay
}
