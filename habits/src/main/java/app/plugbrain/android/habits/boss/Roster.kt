package app.plugbrain.android.habits.boss

/** The arcs of the Trails series the bosses come from. */
enum class Arc { SKY, CROSSBELL, COLD_STEEL }

/** How high a boss stands: the rank and file, the Enforcers, then the Anguis and the strongest. */
enum class Tier { RANK_AND_FILE, ENFORCER, ANGUIS }

/** A boss to fight, from the Trails series: its [title] as the games give it, or empty. */
data class Boss(
  val id: String,
  val name: String,
  val title: String,
  val arc: Arc,
  val tier: Tier,
)

/** Every boss the draft can offer. Their pictures, if any, are the player's own, kept on the phone. */
object Roster {
  val bosses: List<Boss> = listOf(
    Boss("josette", "Josette Capua", "Sky pirate", Arc.SKY, Tier.RANK_AND_FILE),
    Boss("kyle", "Kyle Capua", "Sky pirate", Arc.SKY, Tier.RANK_AND_FILE),
    Boss("don-capua", "Don Capua", "Sky pirate captain", Arc.SKY, Tier.RANK_AND_FILE),
    Boss("colonel-richard", "Colonel Richard", "", Arc.SKY, Tier.RANK_AND_FILE),
    Boss("garcia", "Garcia Rossi", "", Arc.CROSSBELL, Tier.RANK_AND_FILE),
    Boss("sigmund", "Sigmund Orlando", "Head of the Red Constellation", Arc.CROSSBELL, Tier.RANK_AND_FILE),
    Boss("gideon", "Gideon", "G of the Imperial Liberation Front", Arc.COLD_STEEL, Tier.RANK_AND_FILE),
    Boss("vulcan", "Vulcan", "V of the Imperial Liberation Front", Arc.COLD_STEEL, Tier.RANK_AND_FILE),
    Boss("scarlet", "Scarlet", "S of the Imperial Liberation Front", Arc.COLD_STEEL, Tier.RANK_AND_FILE),
    Boss("duvalie", "Duvalie", "The Swift", Arc.COLD_STEEL, Tier.RANK_AND_FILE),
    Boss("ennea", "Ennea", "Iron Maiden", Arc.COLD_STEEL, Tier.RANK_AND_FILE),
    Boss("aines", "Aines", "Iron Maiden", Arc.COLD_STEEL, Tier.RANK_AND_FILE),
    Boss("campanella", "Campanella", "Enforcer No. 0, the Fool", Arc.SKY, Tier.ENFORCER),
    Boss("luciola", "Luciola", "Enforcer No. VI, the Bewitching Bell", Arc.SKY, Tier.ENFORCER),
    Boss("walter", "Walter", "Enforcer No. VIII, the Direwolf", Arc.SKY, Tier.ENFORCER),
    Boss("bleublanc", "Bleublanc", "Enforcer No. X, the Phantom Thief", Arc.SKY, Tier.ENFORCER),
    Boss("renne", "Renne", "Enforcer No. XV", Arc.SKY, Tier.ENFORCER),
    Boss("shirley", "Shirley Orlando", "Enforcer No. XVII", Arc.CROSSBELL, Tier.ENFORCER),
    Boss("lucrezia", "Lucrezia Isselee", "Enforcer No. III, the Golden Butterfly", Arc.COLD_STEEL, Tier.ENFORCER),
    Boss("sharon", "Sharon Kreuger", "Enforcer No. IX", Arc.COLD_STEEL, Tier.ENFORCER),
    Boss("leonhardt", "Leonhardt", "Enforcer No. II, the Sword Emperor", Arc.SKY, Tier.ANGUIS),
    Boss("weissmann", "Georg Weissmann", "Anguis, White Face", Arc.SKY, Tier.ANGUIS),
    Boss("mcburn", "McBurn", "Enforcer No. I", Arc.CROSSBELL, Tier.ANGUIS),
    Boss("mariabell", "Mariabell Crois", "Anguis", Arc.CROSSBELL, Tier.ANGUIS),
    Boss("arianrhod", "Arianrhod", "Anguis VII, the Steel Maiden", Arc.COLD_STEEL, Tier.ANGUIS),
    Boss("vita", "Vita Clotilde", "Anguis II, the Azure Abyss", Arc.COLD_STEEL, Tier.ANGUIS),
  )

  fun boss(id: String): Boss? = bosses.firstOrNull { it.id == id }
}
