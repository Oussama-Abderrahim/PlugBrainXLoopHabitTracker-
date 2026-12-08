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
  <img src="assets/readme/brain-enforcer/today.png" alt="Today screen: the Brain's level and XP, the day's stats, the habits that need you, then habits as tiles in rows by tag, each with its score ring, a tick once done, a health dot and a streak flame" width="24%" />
  <img src="assets/readme/brain-enforcer/gate.png" alt="The gate over a distracting app: a push-ups counter at 13 of 20 that earns 15 minutes, with Another habit and Use banked time" width="24%" />
  <img src="assets/readme/brain-enforcer/time-bank.png" alt="Limits screen in dark mode: minutes left today, 25 minutes in the time bank, and each app's daily limit, one of them changing from tomorrow" width="24%" />
  <img src="assets/readme/brain-enforcer/any-habit.png" alt="Habit editor: Push-ups, tagged Body, counted on the counter 20 times for a 15 minute reward" width="24%" />
</div>

## Why Brain Enforcer?

PlugBrain makes you solve a math problem before you scroll. Brain Enforcer makes you do something you
want more of in your day.

- 📿 **Habits are the toll.** Past an app's daily limit, the gate asks for a habit you can do on the spot: 100 tasbih on the counter, 20 push-ups, one tap or volume press each. Done, and the app opens.
- 🏦 **A time bank.** Every habit earns minutes, at the gate or ahead of time: the morning adhkar, the prayer, the wird, the workout. Spend them at the gate on the app you want. They're gone when the day starts over.
- ⏰ **A must has a deadline.** A daily must with a time of day that isn't done in it is marked missed and costs its minutes. Ticked later? It counts as done in time, and they come back.
- ✅ **Done is done.** A habit done today isn't asked for again. When every habit for now is done, only banked time opens the app.
- 🔒 **No loosening on the spot.** A new app limit only applies from tomorrow, and so does a new start of the day. Today's limit is today's limit.
- 📊 **Your tracker, built in.** Bring your habits and their history from Loop Habit Tracker, with Loop's own scores. Tick them on the Today screen or from home-screen widgets. Daily, on set weekdays, a few times a week or a month; a must, or a bonus.
- 🧠 **A game.** Habits earn XP and level up your Brain; streaks earn shields. Each habit shows how it's doing, and a weekly report sums it up.
- 🔔 **Gentle reminders.** An evening check-in and a nudge or two when a habit slips, never more than you allow, never in quiet hours.
- 🛡️ **No free minutes.** If Android stops the blocking, a notice says so and About shows what to fix. Time an app ran past its limit while the gate was away is taken from the bank once it's back, the same day.
- 🔐 **Private by design.** Like PlugBrain: no internet permission, no account, no analytics. Nothing leaves your phone.

## How it works

1. **Pick the apps that distract you** and give each a daily limit, Digital Wellbeing style. Heads-ups come at 5 and 1 minute left.
1. **Set up your habits,** or bring them in from Loop's *Export as CSV*. Each one is a counter ("سبحان الله وبحمده ×100", "Push-ups ×20") or something you do away from the phone and tick ("the wird", "Duha"). Give it a reward in minutes, a tag, and a time of day if it has one.
1. **Do your habits through the day.** Tick them on the Today screen or a widget, and each one adds its reward to the time bank. Ticked by mistake? Untick it and the minutes go back.
1. **When an app's time is up,** the gate covers it. Spend banked minutes on that app, do a counter habit right there, or tap **Leave App**. If Android kept the gate away, the minutes past the limit are taken from the bank once it's back, the same day.

## Habits

| Kind | Examples | Done | At the gate |
|---|---|---|---|
| **On the counter** | 📿 100 tasbih, 💪 20 push-ups, 🦵 30 squats | Here, a tap or a volume key per count | Yes, it's "do a habit now" |
| **Done, then ticked** | 📖 the wird, 🕌 a prayer, 💧 water, 🚶 10k steps | Away from the phone, then ticked | No, its minutes wait in the bank |

Either kind can have a time of day, such as "until 12:00". The gate only asks for a timed counter
then. For a must due every day or on set weekdays, it's a deadline too: missed, it's marked ✗ and its
minutes leave the bank, which can owe them. Ticked later, it counts as done in time, forgotten only,
and they come back; skipped, too. What the bank owes is paid back first: the next habit's minutes go
there before any app gets them.

A habit is due every day, on set days of the week, or a few times a week or a month. It's a **must**,
or a **bonus**: a bonus earns its minutes and XP, and missing it costs nothing.

<div align="center">
  <img src="assets/readme/brain-enforcer/how-often.png" alt="Habit editor for Qiyam: due on Mondays and Thursdays, a bonus rather than a must, with an optional time of day and a 20 minute reward" width="32%" />
  <img src="assets/readme/brain-enforcer/paid-back.png" alt="The gate in dark mode after 20 push-ups: 10 of the 15 minutes earned paid back what the bank owed, so the app can be unlocked for 5 minutes, or Stay Focused" width="32%" />
</div>

<div align="center">
  <img src="assets/readme/brain-enforcer/widgets.png" alt="Home-screen widgets: habits to tick with Loop's score ring and a health dot, today's habit health with the habits that need you and the Brain's level, and today's time bank with a button to earn more" width="48%" />
</div>

## The game

Everything is worked out from your check marks, Loop's history included, so an untick takes back
what its tick gave. The game takes nothing away for a miss; only the time bank does, for a must
with a time of day.

- **Health.** Each habit is thriving, steady, slipping or falling behind, from Loop's strength and
  its last misses. The ones that need you come first on Today.
- **Streaks and shields.** Days in a row, or weeks or months for a habit counted in them. Every 7
  in a row earns a shield that saves the streak from one miss.
- **XP and the Brain level.** Each habit done earns XP; a full row of a tag and a perfect day earn
  more. With a long history, the Brain starts at level 10, counted from the day that puts it there.
- **A page per habit.** Its strength over 13 weeks, those weeks day by day, and the weekday it slips
  on.
- **The Brain report.** A week or a month: musts kept, strength, perfect days, time earned, time in
  the blocked apps, gates walked away from, and the habits that grew stronger or weaker.

<div align="center">
  <img src="assets/readme/brain-enforcer/habit-page.png" alt="A habit's page: 92% strength, 110 days in a row with a shield, its strength over 13 weeks, and a calendar of those weeks where Fridays are often missed" width="32%" />
  <img src="assets/readme/brain-enforcer/brain-report.png" alt="The Brain report for last week in dark mode: 9 of 15 musts kept, strength 69% and down 1, then in short the perfect days, minutes earned and lost to misses, time in the blocked apps and gates walked away from, and the habits that grew stronger or weaker" width="32%" />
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
