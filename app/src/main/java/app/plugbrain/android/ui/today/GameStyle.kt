package app.plugbrain.android.ui.today

import android.content.res.Resources
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Ladder
import app.plugbrain.android.habits.boss.Rank
import app.plugbrain.android.habits.boss.Roster
import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.FullRow
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.ui.theme.Warning500
import kotlin.math.abs

// The game's own colors beside the app's teal: gold for XP, green and amber for health.
private val XpGoldLight = Color(0xFFB77F00)
private val XpGoldDark = Color(0xFFF2B935)
private val ThrivingLight = Color(0xFF0AAC23)
private val ThrivingDark = Color(0xFF2FC94A)
private val SlippingDark = Color(0xFFFBB315)
private val BehindDark = Color(0xFFF06A6A)
private val FlameLight = Color(0xFFE5773F)
private val FlameDark = Color(0xFFF18A59)
private const val HALF = 0.5f

// The theme has no flag for dark, and a screen can force either: judged from the background.
@Composable
internal fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < HALF

@Composable
internal fun xpColor(): Color = if (isDark()) XpGoldDark else XpGoldLight

@Composable
internal fun flameColor(): Color = if (isDark()) FlameDark else FlameLight

/** The dot of a habit's health, or null for a steady one, which needs none. */
@Composable
internal fun healthColor(health: HabitHealth): Color? = when (health) {
  HabitHealth.THRIVING -> if (isDark()) ThrivingDark else ThrivingLight
  HabitHealth.STEADY -> null
  HabitHealth.SLIPPING -> if (isDark()) SlippingDark else Warning500
  HabitHealth.BEHIND -> if (isDark()) BehindDark else MaterialTheme.colorScheme.error
}

/** A missed day's ✗: the red of a habit falling behind, as in a habit's calendar. */
@Composable
internal fun missedColor(): Color = healthColor(HabitHealth.BEHIND) ?: MaterialTheme.colorScheme.error

/** A habit's health in a word, so it's never told by color alone. */
@Composable
internal fun healthText(health: HabitHealth): String = stringResource(
  when (health) {
    HabitHealth.THRIVING -> R.string.today_health_thriving
    HabitHealth.STEADY -> R.string.today_health_steady
    HabitHealth.SLIPPING -> R.string.today_health_slipping
    HabitHealth.BEHIND -> R.string.today_health_behind
  },
)

/** What a tick or a fight won or lost, as a toast: "Full row: Prayers. +100 XP", "Walter beaten…". */
fun gameMessage(resources: Resources, event: GameEvent): String = when (event) {
  is FullRow -> event.tag?.let { resources.getString(R.string.game_full_row, it, event.xp) }
    ?: resources.getString(R.string.game_full_row_untagged, event.xp)
  GameEvent.PerfectDay -> resources.getString(R.string.game_perfect_day, BrainGame.PERFECT_DAY_XP)
  GameEvent.BackOnPace -> resources.getString(R.string.game_back_on_pace)
  is GameEvent.BossBeaten -> resources.getQuantityString(R.plurals.game_boss_beaten, event.daysToSpare, bossName(event.bossId), event.daysToSpare, event.coins)
  is GameEvent.BossEscaped -> resources.getQuantityString(R.plurals.game_boss_escaped, abs(event.coins), bossName(event.bossId), event.coins)
  is GameEvent.LevelUp -> resources.getString(R.string.game_level_up, event.level, rankName(resources, Ladder(event.level).rank))
  is GameEvent.LevelDown -> resources.getString(R.string.game_level_down, event.level, rankName(resources, Ladder(event.level).rank))
  is GameEvent.RaidWon -> resources.getQuantityString(R.plurals.game_raid_won, event.coins, bossName(event.bossId), event.coins)
  is GameEvent.RaidLost -> resources.getString(R.string.game_raid_lost, bossName(event.bossId))
  is GameEvent.RaidStarted -> resources.getString(R.string.game_raid_started, bossName(event.bossId))
}

/** The name of the boss [bossId] in the roster, or its id for one no longer there. */
fun bossName(bossId: String): String = Roster.boss(bossId)?.name ?: bossId

/** A rank's name: rank and file, Enforcer, Anguis. */
fun rankName(resources: Resources, rank: Rank): String = resources.getString(
  when (rank) {
    Rank.RANK_AND_FILE -> R.string.rank_rank_and_file
    Rank.ENFORCER -> R.string.rank_enforcer
    Rank.ANGUIS -> R.string.rank_anguis
  },
)
