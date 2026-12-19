package app.plugbrain.android.habits.boss

/**
 * Fights and their results as text, to keep in the app's settings. A fight is one line, its weak
 * tag last as it's the player's own text; results are one per line. What can't be read is left out.
 */
object FightCodec {
  private const val SEPARATOR = ';'
  private const val FIGHT_FIELDS = 8

  // Results from before weak spot hits were counted have one field fewer.
  private const val RESULT_FIELDS = 9
  private const val OLD_RESULT_FIELDS = 8

  fun encode(fight: Fight): String = listOf(
    fight.bossId,
    fight.difficulty.name,
    fight.start,
    fight.days,
    fight.health,
    fight.prize,
    flag(fight.isRematch),
    fight.weakTo.orEmpty(),
  ).joinToString(SEPARATOR.toString())

  @Suppress("MagicNumber") // The fields, in order.
  fun decodeFight(text: String?): Fight? {
    val fields = text?.split(SEPARATOR, limit = FIGHT_FIELDS)?.takeIf { it.size == FIGHT_FIELDS } ?: return null
    return runCatching {
      Fight(
        bossId = fields[0],
        difficulty = Difficulty.valueOf(fields[1]),
        start = fields[2].toLong(),
        days = fields[3].toInt(),
        health = fields[4].toLong(),
        prize = fields[5].toInt(),
        isRematch = fields[6] == "1",
        weakTo = fields[7].ifEmpty { null },
      )
    }.getOrNull()
  }

  fun encode(results: List<FightResult>): String = results.joinToString("\n") { result ->
    listOf(
      result.bossId,
      result.difficulty.name,
      flag(result.won),
      result.day,
      result.coins,
      result.daysToSpare,
      flag(result.isRaid),
      flag(result.isRematch),
      result.weakHits,
    ).joinToString(SEPARATOR.toString())
  }

  @Suppress("MagicNumber") // The fields, in order.
  fun decodeResults(text: String?): List<FightResult> = text.orEmpty().lines().mapNotNull { line ->
    val fields = line.split(SEPARATOR).takeIf { it.size == RESULT_FIELDS || it.size == OLD_RESULT_FIELDS } ?: return@mapNotNull null
    runCatching {
      FightResult(
        bossId = fields[0],
        difficulty = Difficulty.valueOf(fields[1]),
        won = fields[2] == "1",
        day = fields[3].toLong(),
        coins = fields[4].toInt(),
        daysToSpare = fields[5].toInt(),
        isRaid = fields[6] == "1",
        isRematch = fields[7] == "1",
        weakHits = fields.getOrNull(8)?.toInt() ?: 0,
      )
    }.getOrNull()
  }

  private fun flag(value: Boolean): String = if (value) "1" else "0"
}
