<div align="center">

<img src="assets/readme/brain-enforcer/icon.png" alt="Brain Enforcer's icon: a brain inside a habit ring, three quarters full, with a gold spark where it ends" width="112" />

# Brain Enforcer

<sub>Built on <a href="https://github.com/msbelaid/PlugBrain"><b>PlugBrain</b></a> by <a href="https://github.com/msbelaid">msbelaid</a> and its contributors. Habits from <a href="https://github.com/iSoron/uhabits"><b>Loop Habit Tracker</b></a>.</sub>

## Do a habit. Earn your scroll.

**Brain Enforcer is a personal Android app that puts one of your habits between you and your distracting apps:**
100 tasbih, 20 push-ups, a page of Quran, a prayer.<br>
No ads, no tracking, no internet needed.

[![Fork of PlugBrain](https://img.shields.io/badge/Fork%20of-PlugBrain-20DFD9)](https://github.com/msbelaid/PlugBrain)
[![Habits from Loop](https://img.shields.io/badge/Habits-Loop%20Habit%20Tracker-0D7777)](https://github.com/iSoron/uhabits)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Android 9+](https://img.shields.io/badge/Android-9%2B%20%28API%2028%29-3DDC84?logo=android&logoColor=white)](#build)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](#build)
[![Last commit](https://img.shields.io/github/last-commit/Oussama-Abderrahim/PlugBrainXLoopHabitTracker-?color=0D7777)](https://github.com/Oussama-Abderrahim/PlugBrainXLoopHabitTracker-/commits/master)

[Why](#why-brain-enforcer) · [How it works](#how-it-works) · [Habits](#habits) · [The game](#the-game) · [Staying on](#staying-on) · [Build](#build) · [Credits](#credits-and-license)

</div>

> [!NOTE]
> **A purely personal project.** Brain Enforcer is fine-tuned to my own muscle memory and needs: my
> habits, my apps, my phone. It isn't meant to be published, and there are no releases or support.
> Read the code or borrow ideas freely; for an app made for everyone, get
> [PlugBrain](https://github.com/msbelaid/PlugBrain).

---

<div align="center">
  <img src="assets/readme/brain-enforcer/today.png" alt="Today screen: the boss fight with Walter, 7,308 of 10,500 health and 4 days left, Instagram wagered, the month's raid on Arianrhod, the level, coins and a victory buff with Shop, Trophies and Records, then the day's stats and the habits that need you" width="24%" />
  <img src="assets/readme/brain-enforcer/gate.png" alt="The gate over a distracting app: a push-ups counter at 13 of 20 that earns 15 minutes, with Another habit and Use banked time" width="24%" />
  <img src="assets/readme/brain-enforcer/time-bank.png" alt="Limits screen in dark mode: minutes left today, 25 minutes in the time bank, and each app's daily limit, one of them changing from tomorrow" width="24%" />
  <img src="assets/readme/brain-enforcer/any-habit.png" alt="Habit editor: Push-ups, tagged Body, counted on the counter 20 times for a 15 minute reward" width="24%" />
</div>

## Why Brain Enforcer?

PlugBrain makes you solve a math problem before you scroll. Brain Enforcer makes you do something you
want more of in your day.

- 📿 **Habits are the toll.** Past an app's daily limit, the gate asks for a habit you can do on the spot: 100 tasbih on the counter, 20 push-ups, one tap or volume press each. Done, and the app opens.
- 🏦 **A time bank.** Every habit earns minutes, at the gate or ahead of time: the morning adhkar, the prayer, the wird, the workout. Spend them at the gate on the app you want. They're gone when the day starts over.
- ⏰ **Every must has a deadline.** One with a time of day, when it ends; any other, when its day ends; a few times a week or month, when its week or month ends, for each time short. Undone, it costs its minutes. Ticked later? It counts as done in time, and they come back.
- ✈️ **Days away.** Travelling? Set the days, ahead or up to two weeks after the fact. Missed musts still cost their minutes, but your streaks wait. Back home, a comeback week spares one missed day per habit and cheers you back to your old pace.
- 📉 **Debt bites.** Start a day owing the time bank, and every app's limit is cut by the debt until tomorrow, even once it's paid back.
- ✅ **Done is done.** A habit done today isn't asked for again. When every habit for now is done, only banked time opens the app.
- 🔒 **No loosening on the spot.** A new app limit only applies from tomorrow, and so does a new start of the day. Today's limit is today's limit.
- 📊 **Your tracker, built in.** Bring your habits and their history from Loop Habit Tracker, with Loop's own scores. Tick them on the Habits tab or from home-screen widgets. Daily, on set weekdays, a few times a week or a month; a must, or a bonus.
- ⚔️ **Boss fights.** Pick a boss for the days you have: every habit is a hit, every miss heals it. Beat it for coins and a level; let it escape and you owe. Spend the coins on treats and passes, take on a monthly raid, and earn trophies and badges. No boss, no free minutes.
- 🔔 **Gentle reminders.** An evening check-in and a nudge or two when a habit slips, never more than you allow, never in quiet hours.
- 🛡️ **No free minutes.** If Android stops the blocking, a notice says so and About shows what to fix. Time an app ran past its limit while the gate was away is taken from the bank once it's back, the same day.
- 🔐 **Private by design.** Like PlugBrain: no internet permission, no account, no analytics. Nothing leaves your phone.

## How it works

1. **Pick the apps that distract you** and give each a daily limit, Digital Wellbeing style. Heads-ups come at 5 and 1 minute left.
1. **Set up your habits,** or bring them in from Loop's *Export as CSV*. Each one is a counter ("سبحان الله وبحمده ×100", "Push-ups ×20") or something you do away from the phone and tick ("the wird", "Duha"). Give it a reward in minutes, a tag, and a time of day if it has one.
1. **Do your habits through the day.** Tick them on the Habits tab or a widget, and each one adds its reward to the time bank. Ticked by mistake? Untick it and the minutes go back.
1. **When an app's time is up,** the gate covers it. Spend banked minutes on that app, do a counter habit right there, or tap **Leave App**. If Android kept the gate away, the minutes past the limit are taken from the bank once it's back, the same day.

## Habits

| Kind | Examples | Done | At the gate |
|---|---|---|---|
| **On the counter** | 📿 100 tasbih, 💪 20 push-ups, 🦵 30 squats | Here, a tap or a volume key per count | Yes, it's "do a habit now" |
| **Done, then ticked** | 📖 the wird, 🕌 a prayer, 💧 water, 🚶 10k steps | Away from the phone, then ticked | No, its minutes wait in the bank |

Either kind can have a time of day, such as "until 12:00". The gate only asks for a timed counter
then. Every must has a deadline: the end of its time of day, or of its day, or of its week or month
for one due a few times in them. Missed, it's marked ✗ and its minutes leave the bank, which can owe
them, once for each time a week or month falls short. Ticked later, it counts as done in time,
forgotten only, and they come back. Or save it from the quick shop with a skip pass, today's miss or
yesterday's, which gives them back and keeps the streak; skipping is never free. What the bank owes
is paid back first: the next habit's minutes go there before any app gets them. And a day that
starts owing has every limit cut by the debt.

A habit is due every day, on set days of the week, or a few times a week or a month. It's a **must**,
or a **bonus**: a bonus earns its minutes and XP, and missing it costs nothing. And it can be **only
in Ramadan**: its days, its nights from the eve of the 1st, or the last ten nights.

<div align="center">
  <img src="assets/readme/brain-enforcer/habits.png" alt="The Habits tab: today's habits as tiles in rows by tag, the ones that need you first, each with its score ring, a tick once done, a health dot and a streak flame" width="32%" />
  <img src="assets/readme/brain-enforcer/how-often.png" alt="Habit editor for Qiyam: due on Mondays and Thursdays, a bonus rather than a must, with an optional time of day and a 20 minute reward" width="32%" />
  <img src="assets/readme/brain-enforcer/paid-back.png" alt="The gate in dark mode after 20 push-ups: 10 of the 15 minutes earned paid back what the bank owed, so the app can be unlocked for 5 minutes, or Stay Focused" width="32%" />
</div>

<div align="center">
  <img src="assets/readme/brain-enforcer/widgets.png" alt="Home-screen widgets: habits to tick with Loop's score ring and a health dot, today's habit health with the habits that need you and the boss's health left, and today's time bank with a button to earn more" width="48%" />
</div>

## The game

Everything is worked out from your check marks, Loop's history included, so an untick takes back
what its tick gave.

- **Health.** Each habit is thriving, steady, slipping or falling behind, from Loop's strength and
  its last misses. The ones that need you come first on Today.
- **Streaks and shields.** Days in a row, or weeks or months for a habit counted in them. Every 7
  in a row earns a shield that saves the streak from one miss.
- **Boss fights.** Pick one of three bosses, named after the Trails series' foes, for 3 to 10 days
  or to Saturday. Its health comes from your last four weeks. Each habit done hits for its XP, twice
  on the boss's weak tag; a cleared row is a critical, a perfect day the ultimate. A must missed
  heals it, unless a shield takes the miss.
- **Coins and levels.** A boss beaten pays coins and a level, and the rank that sets which bosses
  come next: Rank and file, Enforcer, Anguis. One that escapes leaves a debt and comes back for a
  rematch; three losses in a row cost a level. Between fights, the blocked apps stay closed until
  you pick the next boss.
- **Stakes.** A win gives every app 5 more minutes a day for a week; a loss, the boss's curse,
  takes 5 off. Wager an app on a fight, and losing closes it all the next day.
- **The shop.** Coins buy treats, on your honor (a coffee out, a cheat meal, a new game: the menu
  is yours), and passes the app applies: a shield for a streak, a skip, a free night on one app,
  a double bank day. It's closed while you owe coins or minutes.
- **A page per habit.** Its strength over 13 weeks, those weeks day by day, and the weekday it slips
  on.
- **The monthly raid.** A big boss fought all month alongside the others: every habit hits both.
  Beat it before the month ends for 300 coins and two levels; losing it costs nothing.
- **Trophies and records.** A trophy for every boss beaten, and twelve badges to earn in bronze,
  silver and gold, from bosses slain to weeks without debt. Then your week or month: whether it's
  ahead of the one before, musts kept, strength, perfect days, time earned, time in the blocked
  apps, gates walked away from, and the habits that grew stronger or weaker.
- **The Thursday review.** Thursday evening, your week from Friday: ahead of the last one or not,
  what went well, the fights, and the must missed most, with one change to keep it (an hour more, a
  shorter count, five days a week), made only if you tap it.
- **Ramadan.** From a month before, a card counts down and adds Ramadan's habits in one tap: the
  fast, a juz a day, tarawih, sadaqa, and qiyam on the last ten nights. Each shows only in its
  season, its streak waiting for the next. All month, the coins a fight pays count twice. Dates
  from the Umm al-Qura calendar, a day either way for a local sighting.

<div align="center">
  <img src="assets/readme/brain-enforcer/boss-fight.png" alt="A boss fight against Walter, Champion and weak to Reading, with 4 days left: the health bar at 7,308 of 10,500, the month's raid, the level, rank and coins, a victory buff and Instagram wagered, then each day's hits, criticals and the heals of missed musts" width="32%" />
  <img src="assets/readme/brain-enforcer/boss-draft.png" alt="Picking the next boss in dark mode: Instagram wagered on the fight, then Luciola as a Champion rematch weak to Prayers, with a choice of 3, 4 to Saturday, 5, 7 or 10 days, its health and its prize in coins" width="32%" />
  <img src="assets/readme/brain-enforcer/shop.png" alt="The shop: 412 coins and 25 minutes in the time bank, then the passes (a shield, a skip pass, a free night, a double bank day already bought for tomorrow) and the treats on honor, each with its price" width="32%" />
</div>

<div align="center">
  <img src="assets/readme/brain-enforcer/habit-page.png" alt="A habit's page: 92% strength, 110 days in a row with a shield, its strength over 13 weeks, and a calendar of those weeks where Fridays are often missed" width="32%" />
  <img src="assets/readme/brain-enforcer/records.png" alt="Records in dark mode: twelve badges in bronze, silver and gold, such as Slayer at 12 of 25 bosses beaten and Unbroken at 112 of 365 days, then this week, ahead of the week before" width="32%" />
  <img src="assets/readme/brain-enforcer/trophies.png" alt="The trophy wall: Walter beaten with 2 days to spare, the raid on Arianrhod, Leonhardt as a Titan, and more, each with its date and coins" width="32%" />
</div>

<div align="center">
  <img src="assets/readme/brain-enforcer/review.png" alt="The Thursday review: ahead of the week before with 67% of musts kept against 53%, what went well (Walter beaten, two perfect days), the week's fights, and Walk to rescue, missed 5 of 7, with a button to make it 5 days a week" width="32%" />
  <img src="assets/readme/brain-enforcer/ramadan.png" alt="Today in dark mode on the 23rd day of Ramadan: the last ten nights, coins counting twice, the week's review to read, then the boss fight, the raid and the player's card" width="32%" />
</div>

## Staying on

Android, and Xiaomi most of all, stops apps it thinks are idle, the blocking included. Brain
Enforcer keeps an eye on it, so a gate that didn't come up costs nothing it shouldn't.

- **A notice when blocking stops.** Turned off, or on but no longer run: a notification says so,
  with the way to fix it, twice a day at most and never in quiet hours. It goes once blocking is back.
- **Is it running?** About lists what the app needs (the blocking service, usage access, display
  over apps, notifications, battery, and Xiaomi's background pop-ups) and opens whatever is missing.
- **No free minutes.** An app that ran 48 minutes on a 30 minute limit while the gate was away
  owes 18. They're taken from the time bank as soon as the gate or the app sees it, the same day,
  and owed if the bank is short. A toast says so.
- **A journal of everything.** Ticks, gates, the time bank and each day's app and screen time are
  written down, and can be exported as a zip or backed up daily to a folder.

<div align="center">
  <img src="assets/readme/brain-enforcer/running.png" alt="About sheet over the Limits screen: one thing to fix, the blocking service is on but Android stopped it, while usage access, display over other apps, notifications and the battery are fine" width="32%" />
</div>

## Build

Not published anywhere: it's built for one person's phone. Android 9+ (API 28). Needs JDK 17 or newer and the
Android SDK (platform 35).

```bash
./gradlew assembleDebug    # build a debug APK
./gradlew installDebug     # install it on a connected phone
./gradlew test             # unit tests
```

It installs as `app.brainenforcer.android`, next to PlugBrain if that's on the phone. On Xiaomi
phones, turn on Autostart and "Display pop-up windows while running in the background", or the gate
can't open.

How it works in detail is in [docs/brain-enforcer.md](docs/brain-enforcer.md), the choices behind it in
[docs/decisions.md](docs/decisions.md), and how to work on it in [docs/development.md](docs/development.md).

## Credits and license

Built on [PlugBrain](https://github.com/msbelaid/PlugBrain) by [msbelaid](https://github.com/msbelaid)
and its contributors: the blocking service, the permissions flow, the design system and
most of the app come from it. Want the math version? Get PlugBrain on
[F-Droid](https://f-droid.org/packages/app.plugbrain.android/) or at [plugbrain.app](https://plugbrain.app).

Habits, scores and the tracker's format come from [Loop Habit Tracker](https://github.com/iSoron/uhabits)
by [iSoron](https://github.com/iSoron).

GPL-3.0, like both of them. See [LICENSE](LICENSE).
