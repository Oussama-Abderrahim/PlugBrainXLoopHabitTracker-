package app.plugbrain.android.screenshots

import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.Fight
import app.plugbrain.android.habits.boss.FightDay
import app.plugbrain.android.habits.boss.FightOutcome
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.FightState
import app.plugbrain.android.habits.boss.Hit
import app.plugbrain.android.habits.boss.Ladder
import app.plugbrain.android.habits.boss.LimitStake
import app.plugbrain.android.habits.boss.Offer
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.boss.Purchase
import app.plugbrain.android.habits.boss.Roster
import app.plugbrain.android.habits.boss.Shop
import app.plugbrain.android.habits.game.FullRow
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.ui.boss.BossPage
import app.plugbrain.android.ui.boss.draft.DraftOffer
import app.plugbrain.android.ui.boss.draft.DraftState
import app.plugbrain.android.ui.shop.PassBlock
import app.plugbrain.android.ui.shop.PassChoice
import app.plugbrain.android.ui.shop.PassOffer
import app.plugbrain.android.ui.shop.ShopState
import app.plugbrain.android.ui.trophies.Trophies
import java.time.LocalDate

/** A fight against Walter four days in, a week from Sunday, and the draft after Luciola escaped. */
internal object BossSamples {
    // A Wednesday.
    val today: Long = LocalDate.of(2026, 12, 9).toEpochDay()

    private val prayersRow = FullRow("Prayers", "Prayers", 3)

    val days =
        listOf(
            // Sunday: every habit, the prayers' row and a perfect day.
            FightDay(
                today - 3,
                listOf(
                    Hit.Done("fajr", 110, false),
                    Hit.Done("dhuhr", 110, false),
                    Hit.Done("asr", 110, false),
                    Hit.Done("read", 220, true),
                    Hit.Done("pushups", 132, false),
                    Hit.Done("tasbih", 132, false),
                    Hit.Critical(prayersRow, 120),
                    Hit.Ultimate(400),
                ),
                isPerfect = true,
            ),
            FightDay(
                today - 2,
                listOf(
                    Hit.Done("fajr", 110, false),
                    Hit.Done("dhuhr", 110, false),
                    Hit.Done("asr", 110, false),
                    Hit.Done("read", 220, true),
                    Hit.Done("tasbih", 132, false),
                    Hit.Critical(prayersRow, 120),
                    Hit.Blocked("pushups", Hit.Blocked.Reason.STAGGERED),
                ),
                isPerfect = false,
            ),
            FightDay(
                today - 1,
                listOf(
                    Hit.Done("fajr", 110, false),
                    Hit.Done("asr", 110, false),
                    Hit.Done("read", 220, true),
                    Hit.Done("pushups", 132, false),
                    Hit.Done("tasbih", 132, false),
                    Hit.Heal("dhuhr", 110),
                ),
                isPerfect = false,
            ),
            FightDay(
                today,
                listOf(Hit.Done("fajr", 110, false), Hit.Done("read", 220, true), Hit.Done("tasbih", 132, false)),
                isPerfect = false,
            ),
        )

    val walter = Fight("walter", Difficulty.CHAMPION, start = today - 3, days = 7, health = 10_500, prize = 210, weakTo = "Reading")

    // December's raid, from the first: 23 days left.
    val raid =
        FightState(
            Fight("arianrhod", Difficulty.TITAN, start = today - 8, days = 31, health = 46_500, prize = 300),
            days = emptyList(),
            healthLeft = 29_800,
            defeatedOn = null,
            outcome = FightOutcome.ONGOING,
            today = today,
        )

    // 10,500 − 1,334 − 802 − 704 + 110 − 462.
    val fighting =
        BossStatus.Fighting(
            FightState(walter, days, healthLeft = 7_308, defeatedOn = null, outcome = FightOutcome.ONGOING, today = today),
            Ladder(level = 6, lossStreak = 1),
            coins = 412,
            stake = LimitStake("renne", 5, from = today - 5, until = today + 1),
            wager = "com.instagram.android",
            raid = raid,
        )

    val between =
        BossStatus.Between(
            FightResult("luciola", Difficulty.CHAMPION, won = false, day = today - 1, coins = -51),
            Ladder(level = 6, lossStreak = 2),
            coins = 361,
            stake = LimitStake("luciola", -5, from = today, until = today + 6),
            today = today,
            raid = raid,
        )

    /** The apps' names, which screenshots can't get from the phone. */
    val appNames =
        mapOf(
            "com.instagram.android" to "Instagram",
            "com.kiloo.subwaysurf" to "Subway Surfers",
            "com.facebook.katana" to "Facebook",
        )

    val names =
        mapOf(
            "fajr" to "الفجر 🕌",
            "dhuhr" to "الظهر 🕌",
            "asr" to "العصر 🕌",
            "read" to "📖 Read 10 pages",
            "pushups" to "💪 Push-ups",
            "tasbih" to "📿 سبحان الله وبحمده",
        )

    val page = BossPage(fighting, names)

    val draft =
        DraftState(
            offers =
                listOf(
                    DraftOffer(Offer(Roster.boss("luciola")!!, Difficulty.CHAMPION, weakTo = "Prayers", isRematch = true), 7, 10_500),
                    DraftOffer(Offer(Roster.boss("josette")!!, Difficulty.MINION, weakTo = "Body"), 5, 6_000),
                    DraftOffer(Offer(Roster.boss("walter")!!, Difficulty.CHAMPION, weakTo = "Reading"), 7, 10_500),
                    DraftOffer(Offer(Roster.boss("leonhardt")!!, Difficulty.TITAN, weakTo = "Adhkar"), 10, 18_750),
                ),
            lengths = listOf(3, 4, 5, 7, 10),
            toSaturday = 4,
            ladder = Ladder(level = 6, lossStreak = 2),
            coins = 361,
            apps = appNames.map { (id, name) -> PassChoice(id, name) },
            wager = "com.instagram.android",
        )

    val shop =
        ShopState(
            coins = 412,
            bankMinutes = 25,
            passes =
                listOf(
                    PassOffer(Pass.SHIELD, listOf(PassChoice("fajr", "الفجر 🕌", shields = 1), PassChoice("read", "📖 Read 10 pages"))),
                    PassOffer(Pass.SKIP, block = PassBlock.NOTHING_TO_SKIP),
                    PassOffer(Pass.FREE_NIGHT, appNames.map { (id, name) -> PassChoice(id, name) }),
                    PassOffer(Pass.DOUBLE_BANK, block = PassBlock.DOUBLE_BANK_TAKEN),
                ),
            treats = Shop.FIRST_MENU,
            bought =
                listOf(
                    Purchase(today, 250, Pass.DOUBLE_BANK),
                    Purchase(today - 1, 80, name = "☕ Coffee out"),
                    Purchase(today - 3, 120, Pass.SHIELD, target = "fajr"),
                ),
            names = names,
            today = today,
        )

    /** The shop closed: a boss escaped and left a debt. */
    val closedShop = shop.copy(coins = -51, bought = emptyList())

    val trophies =
        Trophies(
            listOf(
                FightResult("walter", Difficulty.CHAMPION, won = true, day = today - 12, coins = 222, daysToSpare = 2),
                FightResult("arianrhod", Difficulty.TITAN, won = true, day = today - 40, coins = 300, daysToSpare = 3, isRaid = true),
                FightResult("leonhardt", Difficulty.TITAN, won = true, day = today - 45, coins = 460),
                FightResult("josette", Difficulty.MINION, won = true, day = today - 52, coins = 104, daysToSpare = 1),
                FightResult("campanella", Difficulty.CHAMPION, won = true, day = today - 60, coins = 216),
            ),
        )
}
