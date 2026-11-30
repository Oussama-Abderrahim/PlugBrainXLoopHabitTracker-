# Habit enforcer: PlugBrain × Loop Habit Tracker

Personal fork. The gate between you and a distracting app is a habit you have to do, not a math
problem. Example: after the time limit on a blocked app, a تسبيح counter asks for 100
«أستغفر الله العظيم…» before the app unlocks.

## Is it feasible? Yes

Most of what the idea needs already exists in PlugBrain. The new part is a different kind of task.

| What you want | What already does it in PlugBrain |
| --- | --- |
| Notice time spent in chosen apps | `MathLockService` (accessibility service) + `UsageLimit` (Android usage stats) |
| Block the app with a full-screen task | `ChallengeActivity`: back is disabled, split screen is caught, the screen reopens if you leave through recents |
| Levels | Progressive difficulty: every solve is +1 level, and every 2 intervals away is −1 |
| More use → higher level | Same rule: solving often (heavy use) climbs, staying away decays |
| Same-level tasks at random | `ChallengeFactory.getChallengeByDifficulty` already picks at random within a level |
| A new kind of task | `Challenge` is an interface, and `ChallengeActivity` already switches on its type |

What was missing and is now on this branch:

- A **habit model** with tasks that take steps (a counter, or a confirmation).
- A **picker** that understands the user's own sparse levels and today's progress.
- A **counter screen** (tap or volume keys), with progress that survives leaving the screen.
- A **reader for Loop's export**.

## What's on this branch

```
habits/                      new pure-Kotlin module (no Android, unit tested)
  Habit, HabitTask           Counter(text, target) | Confirm(text)
  TaskProgress               immutable step counter up to the target
  HabitChallenge             a Habit as a Challenge; resumes today's unfinished round (60/100 → 60)
  TimeWindow                 a daily time slot (can cross midnight); Habit.window, null = any time
  HabitPicker                open slot first, else level + pending-first + random + no immediate repeat
  MyHabits                   the v1 habits and every setting to try: target, level, slot, SLOT_HABITS_FIRST
  loop/LoopHabitsCsv         reads Loop's Habits.csv (quotes, Arabic digits, older column sets)
  loop/LoopHabit.toHabit     YES_NO → Confirm, NUMERICAL ≥ target → Counter, level from Loop "Category"
datastore/HabitsDataManager  today's progress per habit ("day:count"), last habit asked
app/
  repository/ChallengeSource      interface the challenge ViewModel now depends on
  repository/HabitChallengeRepository  habits first, falls back to math when nothing is left to ask
  repository/HabitRepository      the habit list (MyHabits for now)
  ui/challenges/compose/HabitChallengeScreen  card + big round counter with progress ring; "Until 11:30" for timed habits
  ChallengeActivity               shows HabitChallenge, volume keys count a step
```

### Daily limits, Digital Wellbeing style

Each blocked app has its own limits, set from the dashboard's **Daily limits** list:

- **Daily limit** (default 15 min): free use each day. 0 asks for a habit from the first open.
- **Each habit unlocks** (default: the onboarding interval, 5 min): what the first habit done at the
  gate gives. Each next unlock that day gives half (10, 5, 2, 1, 1…), and each one raises the habit
  level, so heavy use gets harder habits for less time.
- Everything starts over at local midnight.

The gate is owed whenever an app's use today (from Android's usage stats) reaches its limit plus
today's unlocks, so nothing about it is saved: a restart or a killed service works it out again.
The rules live in `:blocking` (`AppLimit`, `LimitRules`, `BlockingEngine`); the limits and today's
unlocks in `datastore/AppLimitsDataManager`.

### Habits tab: the tracker from Loop

The main screen has two tabs: **Limits** (the dashboard) and **Habits**, a tracker like Loop's main
list. Each habit shows in its Loop color with its score ring and its last 4 days; a tap cycles a day
through done, not done and unknown, as in Loop.

- **Import** (empty state, or the download icon): pick the zip from Loop's *Settings → Export as
  CSV*. Habits.csv brings the habits (archived ones are kept but hidden), Checkmarks.csv every day's
  check marks. An import replaces what the tab had.
- **Scores** use Loop's own formula (`HabitScore`, from Loop's ScoreList); on a real export they
  match Loop's Scores.csv to every decimal it writes.
- **Saved** as a small text file in the app's private storage (`TrackerCodec`, `TrackerRepository`),
  no database needed; written next to the file first, and an unreadable file is kept aside.
- **Linked with the gate**: finishing a habit at the gate ticks it in the tracker, and a habit
  ticked in the tracker today counts as done for the gate (so a prayer ticked by hand isn't asked).
  Both use the same id, `loop:` + the Loop name.
- Numerical habits show their amounts; entering amounts stays in Loop for now.

### Heads-ups before the gate

Toasts over the app in use, like Digital Wellbeing's: **"YouTube: 5 minutes left"** and **"…1
minute left"** before its gate, and **"YouTube: 40 minutes today"** every 20 minutes of use. Each
shows once; opening an app already inside the 5 minutes says how many are left; nothing shows right
after an unlock (its sheet just gave the minutes), and the 5/1 minute warnings count down again for
the unlocked minutes. The background check wakes at the next warning, not only at the gate. The
defaults are `UsageWarnings` in `:blocking`, ready for a settings screen.

### How a block plays out

1. A blocked app reaches its allowance for today, so `MathLockService` opens `ChallengeActivity` for
   that app.
2. `HabitChallengeRepository` reads the current level, today's progress and the time of day, then
   `HabitPicker` chooses:
   - **Time slots.** A habit with a time slot (a نافلة prayer) is only asked inside it. While the
     slot is open and the habit isn't done today, it comes first, whatever the level.
   - **Level.** Otherwise, habits at the current level. If none, the closest level below. If the current level
     is below every habit, the lowest one.
   - **Pending first.** Within that level, habits not done today come first. Next come counters
     already done today, for another round. Confirmations already done (a prayer) never come back
     the same day.
   - **Random.** Picks at random, and never the same habit twice in a row when there's another.
   - **Fallback.** If nothing at all can be asked, a math challenge, so there's no free unlock.
3. Each tap or volume press counts one step, and the progress is saved right away. Leave at 60/100,
   and the next block resumes at 60.
4. When the target is reached, the unlock sheet opens ("Done", then stay focused or unlock for N
   min, that app's next unlock). Unlocking raises the level by one, capped at your highest habit
   level, and gives only that app its minutes.

### When the gate comes late or never

- **Xiaomi (MIUI, HyperOS)** has its own permission, "Display pop-up windows while running in the
  background", that stops the gate from opening even with "display over other apps". The dashboard
  shows a notice that opens Xiaomi's permission page while it's off.
- **The service stopped**: when PlugBrain's process dies (a crash, or Xiaomi closing it overnight or
  on "clear all"), Android stops the accessibility service and often doesn't start it again, so no
  gate opens until it's turned off and on in Accessibility, or the app is updated. The service now
  logs errors instead of crashing, and the dashboard shows "Android stopped PlugBrain's blocking"
  when the service is on but not running.
- **Prevent it on Xiaomi**: Autostart on, battery "No restrictions", and PlugBrain locked in recent
  apps (long-press its card), so "clear all" doesn't close it.
- **Confirm a crash**: `adb logcat -b crash -d` (crashes since the last reboot) and
  `adb shell dumpsys accessibility` (lists crashed services).
- To see what happened: `adb logcat -s MathLockService` shows each window event and gate launch.

## Loop Habit Tracker integration

Loop has two exports, and both can be read:

| Export | What it has | Use |
| --- | --- | --- |
| **Export as CSV** (zip) | `Habits.csv`: name, type, question, frequency, unit, target type/value, archived, category. No stable id. | Parsed now (`LoopHabitsCsv`). Habits are known by name. |
| **Full backup** (`.db`, SQLite) | `Habits` table with `uuid`, and `Repetitions` (history; numeric values ×1000) | Next step. Android opens it with `SQLiteDatabase`. A stable `uuid` beats names. |

Mapping (`LoopHabit.toHabit`):

- **YES_NO** (الفجر, الورد الأول…) → `Confirm`: one deliberate tap once it's done. Asked once a day.
- **NUMERICAL, AT_LEAST N** (a tasbih of 100) → `Counter(target = N)`.
- **NUMERICAL, AT_MOST** (limits like "≤ 2 coffees") → skipped. There's nothing to *do*.
- **Archived** → skipped.
- **Level** → the number in Loop's **Category** field ("2", "Level 2", "مستوى ٢"). So you can level
  your habits inside Loop before exporting. Without a number, the default level applies.

Habits like *No bread before 12* are "avoid" habits. They map to a Confirm, but they make poor gates.
The import screen (next step) should let you untick them.

**Writing completions back into Loop is possible.** Loop's own `.db` importer merges by `uuid`
(`LoopDBImporter`). So a later version can add the gate completions to your backup and hand it back
to Loop to import. The HabitBull CSV importer isn't suitable for this: it always creates new habits.

## v1: three habits from the Loop export

The export (Loop's "Export as CSV", 2026-11-29) has 21 daily yes/no habits, in four colors:

| Color in Loop | Habits | Fit as a gate |
| --- | --- | --- |
| Green | the five prayers at the masjid, الورد الأول / الثاني | Confirmations. Prayers depend on being at the masjid, so they make poor gates. |
| Orange | three "no bread" habits; نافلة الضحى / الظهر / المغرب / العشاء, قيام الليل | The نوافل fit, each in its time slot. "Avoid" habits don't. |
| Olive | أذكار الصباح / المساء | Good later, as a read-through task in the morning and evening slots. |
| Blue | وحده لا شريك له, سبحان الله وبحمده, أستغفر الله العظيم, الصلاة على النبي | The best fit: done on the spot, on a counter. |

What the CSV doesn't have: counts (they're all yes/no in Loop), levels (no Category column), and
reminder times. So targets, levels and time slots are set in `MyHabits` for now.

The v1 picks:

| Habit | Task | When | Level |
| --- | --- | --- | --- |
| 📿 سبحان الله وبحمده | Counter ×100 | Any time | 0 |
| 📿 أستغفر الله العظيم | Counter ×100 of the full phrase | Any time | 1 |
| 🛐 نافلة الضحى | Confirm («صلِّ ركعتي الضحى») | 09:00–11:30, fixed for now | 0 (first in its slot) |

Ids are `loop:` + the exact Loop name, checked against the export, so completions can go back to
the same Loop habits later.

## Checks

All of these pass: `./gradlew ktlintCheck detekt test verifyPaparazziDebug :app:lintRelease assembleDebug`
(672 unit tests, screenshots recorded for every new screen).

The instrumented tests (`app/src/androidTest`, they need an emulator) still compile but drive the
old math gate and the old shared interval, so they need rewriting for habits and daily limits.

`MissingTranslation` is off in `lint.xml`: new strings start in English and the other languages
catch up later.

## Next steps (suggested order)

1. **Try it on the phone.** Set a small daily limit on one app, use it past the limit, and check the
   gate, the unlock minutes halving, and the Xiaomi notice. Rewrite the instrumented tests.
2. **Import.** In Loop, export the full backup (`.db`). Then build an import screen: file picker,
   read `Habits`, tick which habits act as gates, set their levels, targets and time slots. Persist
   the habits (Room or a JSON file) in place of `MyHabits`.
3. **Prayer-time slots.** Work out each نافلة's slot from the day's prayer times (e.g. the Adhan
   library) for a city typed once, in place of fixed times. قيام الليل crosses midnight, so its
   "day" has to end at Fajr rather than at midnight.
4. **Levels and onboarding.** Remap the onboarding presets (Beginner 0 / Intermediate 5 / Expert 10
   are math levels) to habit levels; today Intermediate/Expert just sit on the top habit level. Ask
   for daily limits in onboarding instead of the interval.
5. **Rebrand the copy.** "Let's slow down", the onboarding and accessibility texts mention math. Add
   Arabic strings (the app already has `values-ar`).
6. **Task polish.** An optional full-screen dark "energy saver" counter, like your second
   screenshot. Hold-to-confirm for `Confirm` tasks.
7. **Write-back to Loop** through the `.db` merge described above, so check marks made here (by
   hand or at the gate) reach Loop. Until then, re-importing replaces them with Loop's.
8. **Day boundaries.** Progress resets at local midnight. Weekly habits (3/7) are asked daily for now,
   so use Loop's frequency to tell when a habit is really due.

## Things to keep in mind

- **Honor system.** For now the app trusts you: 100 taps count as 100 adhkar, and a confirmation
  as the prayer done.
- **Android permissions.** The accessibility service, usage access and display over other apps are
  all needed, as in PlugBrain. On phones with aggressive battery management (Xiaomi/HyperOS, and
  others), also allow autostart and "no restrictions" for battery, or the service gets killed.
- **License.** PlugBrain and Loop are both GPL-3.0, so code and ideas can move between them. If you
  ever distribute the app, it stays GPL-3.0.
- **Upstream.** This fork matches `msbelaid/PlugBrain` master at `3d771f3`. Keeping the habit code in
  its own module and behind `ChallengeSource` keeps merges from upstream easy.
