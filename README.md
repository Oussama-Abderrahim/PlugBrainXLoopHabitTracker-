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

[Why](#why-brain-enforcer) · [How it works](#how-it-works) · [Habits](#habits) · [Build](#build) · [Credits](#credits-and-license)

</div>

> [!NOTE]
> **A purely personal project.** Brain Enforcer is fine-tuned to my own muscle memory and needs: my
> habits, my apps, my phone. It isn't meant to be published, and there are no releases or support.
> Read the code or borrow ideas freely; for an app made for everyone, get
> [PlugBrain](https://github.com/msbelaid/PlugBrain).

---

<div align="center">
  <img src="assets/readme/brain-enforcer/today.png" alt="Today screen: the day's stats, then habits as tiles in rows by tag: adhkar, body (push-ups, squats, steps, water), prayers and reading, each with its score ring and a tick once done" width="24%" />
  <img src="assets/readme/brain-enforcer/gate.png" alt="The gate over a distracting app: a push-ups counter at 13 of 20 that earns 15 minutes, with Another habit and Use banked time" width="24%" />
  <img src="assets/readme/brain-enforcer/time-bank.png" alt="Limits screen in dark mode: minutes left today, 25 minutes in the time bank, and each app's daily limit, one of them changing from tomorrow" width="24%" />
  <img src="assets/readme/brain-enforcer/any-habit.png" alt="Habit editor: Push-ups, tagged Body, counted on the counter 20 times for a 15 minute reward" width="24%" />
</div>

## Why Brain Enforcer?

PlugBrain makes you solve a math problem before you scroll. Brain Enforcer makes you do something you
want more of in your day.

- 📿 **Habits are the toll.** Past an app's daily limit, the gate asks for a habit you can do on the spot: 100 tasbih on the counter, 20 push-ups, one tap or volume press each. Done, and the app opens.
- 🏦 **A time bank.** Every habit earns minutes, at the gate or ahead of time: the morning adhkar, the prayer, the wird, the workout. Spend them at the gate on the app you want. They're gone when the day starts over.
- 📈 **Harder as you scroll more.** Each unlock raises the gate's level, so heavy use asks for longer habits. Time away brings it back down.
- 🔒 **No loosening on the spot.** A new app limit only applies from tomorrow, and so does a new start of the day. Today's limit is today's limit.
- 📊 **Your tracker, built in.** Bring your habits and their history from Loop Habit Tracker, with Loop's own scores. Tick them on the Today screen or from home-screen widgets.
- 🔐 **Private by design.** Like PlugBrain: no internet permission, no account, no analytics. Nothing leaves your phone.

## How it works

1. **Pick the apps that distract you** and give each a daily limit, Digital Wellbeing style. Heads-ups come at 5 and 1 minute left.
1. **Set up your habits,** or bring them in from Loop's *Export as CSV*. Each one is a counter ("سبحان الله وبحمده ×100", "Push-ups ×20") or something you do away from the phone and tick ("the wird", "Duha"). Give it a reward in minutes, a tag, and a time of day if it has one.
1. **Do your habits through the day.** Tick them on the Today screen or a widget, and each one adds its reward to the time bank. Ticked by mistake? Untick it and the minutes go back.
1. **When an app's time is up,** the gate covers it. Spend banked minutes on that app, do a counter habit right there, or tap **Leave App**.

## Habits

| Kind | Examples | Done | At the gate |
|---|---|---|---|
| **On the counter** | 📿 100 tasbih, 💪 20 push-ups, 🦵 30 squats | Here, a tap or a volume key per count | Yes, it's "do a habit now" |
| **Done, then ticked** | 📖 the wird, 🕌 a prayer, 💧 water, 🚶 10k steps | Away from the phone, then ticked | No, its minutes wait in the bank |

Either kind can have a time of day, such as "until 12:00". The gate only asks for a timed counter
then, and a late tick still counts.

<div align="center">
  <img src="assets/readme/brain-enforcer/widgets.png" alt="Home-screen widgets: habits to tick with Loop's score ring, and today's time bank with a button to earn more" width="48%" />
</div>

## Build

Not published anywhere: it's built for one person's phone. Android 9+ (API 28). Needs JDK 17 or newer and the
Android SDK (platform 35).

```bash
./gradlew assembleDebug    # build a debug APK
./gradlew installDebug     # install it on a connected phone
./gradlew test             # unit tests
```

It installs as `app.plugbrain.android`, so it replaces PlugBrain if that's on the phone. On Xiaomi
phones, turn on Autostart and "Display pop-up windows while running in the background", or the gate
can't open.

How it works in detail is in [docs/brain-enforcer.md](docs/brain-enforcer.md), the choices behind it in
[docs/decisions.md](docs/decisions.md), and how to work on it in [docs/development.md](docs/development.md).

## Credits and license

Built on [PlugBrain](https://github.com/msbelaid/PlugBrain) by [msbelaid](https://github.com/msbelaid)
and its contributors: the blocking service, the permissions flow, the levels, the design system and
most of the app come from it. Want the math version? Get PlugBrain on
[F-Droid](https://f-droid.org/packages/app.plugbrain.android/) or at [plugbrain.app](https://plugbrain.app).

Habits, scores and the tracker's format come from [Loop Habit Tracker](https://github.com/iSoron/uhabits)
by [iSoron](https://github.com/iSoron).

GPL-3.0, like both of them. See [LICENSE](LICENSE).
