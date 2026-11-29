package app.plugbrain.android.ui.challenges.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonPrimary
import app.plugbrain.android.ui.theme.PlugBrainTheme
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay

// Lets the full ring register before the unlock sheet covers it.
private const val HABIT_UNLOCK_SHEET_DELAY_MILLIS = 600L

/**
 * A habit as the challenge: its text on a card and a big counter to tap, like a تسبيح. The volume
 * keys count too (see ChallengeActivity), so there's no need to look at the screen. Finishing the
 * task asks to stay focused or unlock, like a correct answer does.
 */
@Composable
fun HabitChallengeScreen(
  challenge: HabitChallenge,
  progress: TaskProgress,
  unlockMinutes: Int,
  onStep: () -> Unit,
  onUnlockApp: () -> Unit,
  onExitChallenge: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showUnlockSheet by rememberSaveable(challenge) { mutableStateOf(false) }
  val haptics = LocalHapticFeedback.current

  LaunchedEffect(progress.isComplete) {
    if (progress.isComplete) {
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
      delay(HABIT_UNLOCK_SHEET_DELAY_MILLIS)
      showUnlockSheet = true
    }
  }

  HabitChallengeContent(
    habitName = challenge.habit.name,
    taskText = challenge.habit.task.text,
    isConfirmation = challenge.habit.task is HabitTask.Confirm,
    progress = progress,
    availableUntil = challenge.habit.window?.end?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
    onStep = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onStep()
    },
    onExitChallenge = onExitChallenge,
    modifier = modifier,
  )

  if (showUnlockSheet) {
    UnlockSheet(
      unlockMinutes = unlockMinutes,
      onUnlockApp = onUnlockApp,
      onStayFocusedClick = onExitChallenge,
      title = stringResource(R.string.habit_challenge_done),
    )
  }
}

@Composable
internal fun HabitChallengeContent(
  habitName: String,
  taskText: String,
  isConfirmation: Boolean,
  progress: TaskProgress,
  onStep: () -> Unit,
  onExitChallenge: () -> Unit,
  modifier: Modifier = Modifier,
  availableUntil: String? = null,
) {
  val entrance = rememberEntranceState()

  Scaffold(modifier = modifier) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .consumeWindowInsets(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 32.dp, vertical = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(Modifier.height(16.dp))
      ChallengeHeader(entrance)
      Spacer(Modifier.height(24.dp))
      Column(
        modifier = Modifier
          .widthIn(max = 400.dp)
          .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(32.dp),
      ) {
        EntranceItem(entrance, order = 2) {
          HabitTextCard(
            name = habitName,
            text = taskText,
            availableUntil = availableUntil,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        EntranceItem(entrance, order = 3) {
          HabitCounter(progress = progress, isConfirmation = isConfirmation, onStep = onStep)
        }
        EntranceItem(entrance, order = 4) {
          PlugButtonPrimary(
            text = stringResource(R.string.challenge_leave_app),
            onClick = onExitChallenge,
            icon = Icons.AutoMirrored.Filled.ExitToApp,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }
  }
}

// The habit's name, the phrase to repeat or what to confirm when it says more than the name, and
// when its time slot ends, for a habit that has one.
@Composable
private fun HabitTextCard(
  name: String,
  text: String,
  modifier: Modifier = Modifier,
  availableUntil: String? = null,
) {
  OutlinedCard(
    modifier = modifier,
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(width = 1.dp, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = name,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
      )
      if (text != name) {
        Text(
          text = text,
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )
      }
      if (availableUntil != null) {
        Text(
          text = stringResource(R.string.habit_challenge_until, availableUntil),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

// A big round button that counts one per tap, ringed by the progress towards the target.
@Composable
private fun HabitCounter(
  progress: TaskProgress,
  isConfirmation: Boolean,
  onStep: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fraction by animateFloatAsState(targetValue = progress.fraction, label = "habit progress")
  val ringColor = if (progress.isComplete) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Box(
      modifier = Modifier
        .size(220.dp)
        .clip(CircleShape)
        .clickable(
          enabled = !progress.isComplete,
          onClickLabel = stringResource(R.string.habit_challenge_count_one),
          onClick = onStep,
        ),
      contentAlignment = Alignment.Center,
    ) {
      CircularProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxSize(),
        color = ringColor,
        strokeWidth = 12.dp,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(28.dp)
          .background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        if (progress.isComplete || isConfirmation) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(72.dp),
          )
        } else {
          Text(
            text = progress.count.toString(),
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }
    }
    if (!isConfirmation) {
      Text(
        text = stringResource(R.string.habit_challenge_progress, progress.count, progress.target),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }
    Text(
      text = stringResource(
        if (isConfirmation) R.string.habit_challenge_confirm_hint else R.string.habit_challenge_counter_hint,
      ),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

private val PreviewHabit = Habit(
  id = "istighfar",
  name = "📿 أستغفر الله العظيم",
  level = 1,
  task = HabitTask.Counter(text = "أستغفر الله العظيم الذي لا إله إلا هو الحي القيوم وأتوب إليه", target = 100),
)

@Preview(showSystemUi = true)
@Composable
private fun HabitChallengeScreenPreview() {
  PlugBrainTheme(dynamicColor = false) {
    HabitChallengeScreen(
      challenge = HabitChallenge(PreviewHabit),
      progress = TaskProgress(count = 37, target = 100),
      unlockMinutes = 5,
      onStep = {},
      onUnlockApp = {},
      onExitChallenge = {},
    )
  }
}

@Preview(name = "Timed confirmation", showSystemUi = true)
@Composable
private fun HabitChallengeConfirmationPreview() {
  PlugBrainTheme(dynamicColor = false) {
    HabitChallengeContent(
      habitName = "🛐 نافلة الضحى",
      taskText = "صلِّ ركعتي الضحى",
      isConfirmation = true,
      progress = TaskProgress(count = 0, target = 1),
      availableUntil = "11:30",
      onStep = {},
      onExitChallenge = {},
    )
  }
}
