# Habit Enforcer (working title)

A personal Android app. When the time limit on a distracting app runs out, the app is blocked until
you do one of your habits: a tasbih counted 100 times, or confirming a prayer.

## How it works

- **Pick the apps that distract you** and how many minutes you get on them.
- **When the time is up,** a full-screen task stands between you and the app. Finish it to unlock
  the app for a while, or leave.
- **The tasks are your habits,** imported from [Loop Habit Tracker](https://github.com/iSoron/uhabits).
  A counter for adhkar (tap the circle or press a volume key), or a one-tap confirmation for a prayer.
- **Levels follow your usage.** Each unlock raises the level and time away lowers it, so heavy use
  asks for heavier habits. Habits of the same level come up at random, and the ones you haven't
  done today come first.

## Status

Early work in progress. Nothing is released and there are no screenshots yet.

The code is on the
[`project/habit-enforcer-exploration-2fztwi`](https://github.com/Oussama-Abderrahim/PlugBrainXLoopHabitTracker-/tree/project/habit-enforcer-exploration-2fztwi)
branch until the first build on a device is checked. Design notes and next steps are in
[docs/habit-enforcer.md](https://github.com/Oussama-Abderrahim/PlugBrainXLoopHabitTracker-/blob/project/habit-enforcer-exploration-2fztwi/docs/habit-enforcer.md).

## Build

Android 9+ (API 28). Needs JDK 17 or newer and the Android SDK (platform 35).

```bash
./gradlew assembleDebug    # build a debug APK
./gradlew installDebug     # install it on a connected phone
./gradlew test             # unit tests
```

## Credits and license

Built on [PlugBrain](https://github.com/msbelaid/PlugBrain) by [msbelaid](https://github.com/msbelaid)
and its contributors. The blocking, the levels and most of the app come from it. Habits come from
[Loop Habit Tracker](https://github.com/iSoron/uhabits).

GPL-3.0, like both of them. See [LICENSE](LICENSE).
