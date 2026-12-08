# Working on Brain Enforcer

Commands, the code map, and the pitfalls met so far. What the app does is in
[brain-enforcer.md](brain-enforcer.md), the choices behind it in [decisions.md](decisions.md), and
the general rules (design system, screenshots, strings) in [AGENTS.md](../AGENTS.md).

## Setup

- JDK 17 or newer, the Android SDK with platform 35, and `sdk.dir` in `local.properties` (not
  committed).
- **Claude cloud environment** ("PlugBrainXLoopHabitTracker"): its setup script installs the SDK at
  `/opt/android-sdk`, and `~/.gradle/init.d/maven-central-mirror.gradle` puts Google's Maven Central
  mirror (`maven-central.storage-download.googleapis.com`) first for everything but `androidx.*`
  and `com.android.*`, which come from `dl.google.com`. The network allows both.
- On a PC with Android Studio, open the project and run it as usual.

## Checks

Run formatting on its own first: in the same invocation as the checks it makes them fail for
nothing.

```bash
./gradlew ktlintFormat
./gradlew ktlintCheck detekt test verifyPaparazziDebug :app:lintRelease assembleDebug compileDebugAndroidTestKotlin
```

The instrumented tests (`app/src/androidTest`) only compile here; they need an emulator. They set a
1-minute limit and a 3-tap test habit, and haven't been run since they were rewritten for habits.

## Screenshots

- Every new screen gets screenshot tests in light (`snapshotWithLargeFont`, which also covers the
  largest font) and dark. Record with `./gradlew :app:recordPaparazziDebug :designsystem:recordPaparazziDebug`
  and look at the images before committing them.
- README pictures: `README_SCREENSHOTS=true ./gradlew :app:recordPaparazziDebug --tests '*ReadmeScreenshots'`,
  then move the ten `ReadmeScreenshots_*` images to `assets/readme/brain-enforcer/` (crop the
  widgets one to its top 352 px) and delete them from `app/src/test/snapshots/images/`. A sheet is
  drawn inside the phone frame with `LocalInlineSheets`, rather than in a window of its own.
- PlugBrain's store screenshot generator was removed with the math challenge it showed; the
  fastlane store listing is PlugBrain's, unused here.

## Getting it on the phone

- **For the phone, build a release:** `./gradlew :app:assembleRelease -PsignWithTestKey` writes
  `app/build/outputs/apk/release/app-release.apk` (about 5 MB, optimized by R8, smoother than
  debug). It's signed with the committed `app/ci-test.keystore`, the same in every session, so it
  installs over the last one and keeps the data. App id `app.brainenforcer.android`.
- `./gradlew assembleDebug` writes `app/build/outputs/apk/debug/app-debug.apk` (about 70 MB, slower),
  a separate app (`app.brainenforcer.android.debug`) signed with the session's own debug key: a
  new session's debug build won't install over an old one without uninstalling it.
- Play Protect warns about an unknown app: "More details", "Install anyway".
- **Xiaomi (HyperOS/MIUI)**: Autostart on, battery "No restrictions", "Display pop-up windows while
  running in the background" on, and Brain Enforcer locked in recent apps. Without them the gate
  opens late or never, and Android stops the accessibility service.
- Debugging: `adb logcat -s MathLockService` (window events, gate launches), `adb logcat -b crash -d`
  (crashes), `adb shell dumpsys accessibility` (crashed services).

## Code map

```
habits/      pure Kotlin, no Android
  Habit, HabitTask (Counter | Confirm), HabitSetup (task, time of day, reward, schedule, bonus)
  HabitPicker                the gate's choice: not done today, open time slot first, random
  HabitDay                   epochDay(millis, zone, dayStart), timeOfDay
  HabitSchedule              how often a habit is due, and Due (done, due, met, off) on a day
  MyHabits                   presets for the four adhkar, and a new install's starter tracker
  loop/LoopHabit             a habit as Loop has it, with its stable id; LoopHabitsCsv reads Habits.csv
  tracker/Tracker            habits, check marks and setups; TrackerEdits adds, deletes, merges imports
  tracker/TrackerCodec       the save file (version 2: ids and setups); HabitScore is Loop's formula
  tracker/TrackerTables      habits.csv and checkmarks.csv for the export
  journal/                   JournalEvent (every event and its meaning), JournalEntry, JournalCodec
  game/                      HabitHistory (days and periods kept or missed), Streak (and shields),
                             HabitHealth, BrainGame (XP, full rows, perfect days, BrainLevel)
  stats/                     HabitReport (a habit's page), BrainReport (a week or month)
  misses/                    Misses (which musts are missed as their time ends, and what that moves),
                             MissLedger (the days settled lately, saved as text)
blocking/    pure Kotlin
  AppLimit, LimitRules, Unlocks, TimeBank, DayLocked (a change applies from tomorrow)
  BlockingEngine, UsageWarnings / WarningTracker
datastore/   DataStore preferences, one file per area
  AppLimitsDataManager (limits as DayLocked, unlocks), TimeBankDataManager, SettingsDataManager
  (day start), HabitsDataManager (gate counts), WidgetsDataManager, DayLockedCodec,
  RemindersDataManager (ReminderSettings, and ReminderLog: today's count, mutes, alerts),
  GameDataManager (the day the Brain counts from, the misses' ledger), WatchDataManager
app/
  util/Clock, Days           every "what day is it": clock.today(), dayOf(), startOfDay()
  repository/                TrackerRepository (tracker.csv), HabitRepository (gateHabits = counters),
                             HabitChallengeRepository (the gate), HabitTicks (ticks and rewards),
                             AppLimitsRepository (blocking state, TimeBankAccess),
                             MissedHabits (marks a miss, moves its minutes), BrainCountsFrom
  service/MathLockService    the accessibility service that blocks
  stats/                     Journal (journal.csv), DayClose (a finished day's usage), DataExport (zip),
                             BackupFolder (daily backup), DailyStats (runs both once a day)
  watch/                     BlockingWatch (a notice when blocking stopped), StoppedAlerts (when),
                             BlockingWatchReceiver (its alarm, boot, app updated)
  reminders/                 ReminderPlanner (the rules: ReminderTimes when, ReminderPicks what),
                             Reminders (alarm, notifications, Done and Mute), ReminderActionsReceiver
  ui/today                   Today tab        ui/habits      Habits tab    ui/habits/editor  CRUD
  ui/main                    Limits tab and DashboardCards  ui/challenges  the gate, NoHabitScreen, bank sheets
  ui/applimits, ui/daystart  settings sheets               widgets/       home-screen widgets
  ui/reminders               the Reminders sheet, and the permission to notify
  ui/habitpage               a habit's page, its charts  ui/report   the Brain report
  ui/about                   About: whether the app runs as it should (AboutCheck), the credit
```

## Rules of thumb

- **Days**: never call `epochDay(clock.now())` or `System.currentTimeMillis()` for "today"; use the
  `Clock` extensions, so the user's day start applies. `SystemClock` follows the setting,
  test clocks start days at midnight.
- **Settings the user could loosen on the spot** (limits, day start) go through `DayLocked`.
- **Rewards** go through `HabitTicks` (ticks) or the gate's view model (finished counters), never
  straight to the bank, so an untick can take them back. Misses go through `MissedHabits`, which
  `HabitTicks` asks to settle after every change.
- **The Brain's XP** always counts from `getBrainCountsFrom()`: pass it to `BrainGame` and `todayHabits`.
- **Personal data** never goes in the repo: test fixtures use made-up check marks.

## Pitfalls met so far

- **detekt**: at most 11 functions per class and 15 per file (composables count), `ReturnCount` 2,
  `ComplexCondition` under 4 parts, destructuring up to 3 entries. `MagicNumber` ignores property
  declarations, named arguments and `@Composable` functions, so name constants. A generic catch
  needs `@Suppress("TooGenericExceptionCaught")` with a reason; prefer a `CoroutineExceptionHandler`.
- **Lint** (warnings are errors): `NonObservableLocale` (use `LocalConfiguration.current.locales[0]`),
  `UnusedResources`, `UseKtx`; widget XML attributes from API 31 go in `xml-v31/`.
- **Theme**: it sets no `primaryContainer`, `secondaryContainer` or `surfaceContainer`, so Material
  defaults show lavender; give switches, tracks and indicators explicit colors.
- **Paparazzi**: provide `LocalInspectionMode` for screens with entrance animations; expand sheets
  in a `LaunchedEffect` or they snapshot blank; RemoteViews refuse the AppCompat `ImageView` of the
  rule's first render session, so call `unsafeUpdateConfig` before applying them; use
  `screenHeight` for tall screens.
- **Compose**: a `FlowRow` of fixed-width tiles needs widths rounded down, or the last tile wraps.
- **Strings**: new ones in English only, in `values/strings.xml`.
