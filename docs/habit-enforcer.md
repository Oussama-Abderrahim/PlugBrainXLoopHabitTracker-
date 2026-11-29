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
  Habit, HabitTask           Counter(text, target, minMillisPerStep) | Confirm(text)
  TaskProgress               immutable step counter; drops steps closer than minMillisPerStep (400 ms default)
  HabitChallenge             a Habit as a Challenge; resumes today's unfinished round (60/100 → 60)
  HabitPicker                level + pending-first + random + no immediate repeat
  StarterHabits              8 adhkar on levels 0–2 until your Loop data is imported
  loop/LoopHabitsCsv         reads Loop's Habits.csv (quotes, Arabic digits, older column sets)
  loop/LoopHabit.toHabit     YES_NO → Confirm, NUMERICAL ≥ target → Counter, level from Loop "Category"
datastore/HabitsDataManager  today's progress per habit ("day:count"), last habit asked
app/
  repository/ChallengeSource      interface the challenge ViewModel now depends on
  repository/HabitChallengeRepository  habits first, falls back to math when nothing is left to ask
  repository/HabitRepository      the habit list (starter set for now)
  ui/challenges/compose/HabitChallengeScreen  card + big round counter with progress ring
  ChallengeActivity               shows HabitChallenge, volume keys count a step
```

### How a block plays out

1. The time limit runs out on a blocked app, so `MathLockService` opens `ChallengeActivity`.
2. `HabitChallengeRepository` reads the current level and today's progress, then `HabitPicker`
   chooses:
   - **Level.** Habits at the current level. If none, the closest level below. If the current level
     is below every habit, the lowest one.
   - **Pending first.** Within that level, habits not done today come first. Next come counters
     already done today, for another round. Confirmations already done (a prayer) never come back
     the same day.
   - **Random.** Picks at random, and never the same habit twice in a row when there's another.
   - **Fallback.** If nothing at all can be asked, a math challenge, so there's no free unlock.
3. Each tap or volume press counts one step, and the progress is saved right away. Leave at 60/100,
   and the next block resumes at 60.
4. When the target is reached, the existing unlock sheet opens ("Done", then stay focused or unlock
   for N min). Solving raises the level by one, capped at your highest habit level.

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

## Verified here, and what wasn't

This cloud session can't reach `dl.google.com`, so the Android Gradle build (AGP, AndroidX, SDK)
can't configure here.

- ✅ `:habits` (40 tests) and `:challenges` (74 tests): compiled and passed with Kotlin 2.4.21 in a
  stand-alone JVM build.
- ✅ ktlint 1.0.1 and detekt 1.23.8 (+ compose rules), with the repo's config, on every new or
  changed file in `app`, `datastore`, `habits`: clean.
- ⚠️ **Not compiled here:** the `app` and `datastore` changes, `HabitChallengeViewModelTest`,
  `HabitsDataManagerTest`, and the new screenshot test.

On the PC, first run:

```bash
./gradlew :habits:test :datastore:test :app:testDebugUnitTest
./gradlew :app:recordPaparazziDebug --tests '*HabitChallengeScreenScreenshotTest*'   # new screen's images
./gradlew assembleDebug
```

## Next steps (suggested order)

1. **Build on the PC.** Fix anything the first compile finds, record the screenshots, install, and
   try a real block.
2. **Import.** In Loop, export the full backup (`.db`). Then build an import screen: file picker,
   read `Habits`, tick which habits act as gates, set their levels. Persist the habits (Room or a
   JSON file) in place of `StarterHabits`.
3. **Levels.** Remap the onboarding presets (Beginner 0 / Intermediate 5 / Expert 10 are math
   levels) to habit levels. Today Intermediate/Expert just sit on the top habit level. Then update
   the dashboard ("Next challenge: level X of Y" and the sample challenge still read math).
4. **Rebrand the copy.** "Let's slow down", the onboarding and accessibility texts mention math. Add
   Arabic strings (the app already has `values-ar`).
5. **Task polish.** Per-habit `minMillisPerStep` (long adhkar deserve a slower floor). An optional
   full-screen dark "energy saver" counter, like your second screenshot. Hold-to-confirm for
   `Confirm` tasks.
6. **Write-back to Loop** through the `.db` merge described above.
7. **Day boundaries.** Progress resets at local midnight. Weekly habits (3/7) are asked daily for now,
   so use Loop's frequency to tell when a habit is really due.

## Things to keep in mind

- **Honor system.** A counter can't know you actually said the dhikr. The minimum gap between steps
  stops mindless mashing, and that's all it does. Confirmations are self-reported.
- **Android permissions.** The accessibility service, usage access and display over other apps are
  all needed, as in PlugBrain. On phones with aggressive battery management (Xiaomi/HyperOS, and
  others), also allow autostart and "no restrictions" for battery, or the service gets killed.
- **License.** PlugBrain and Loop are both GPL-3.0, so code and ideas can move between them. If you
  ever distribute the app, it stays GPL-3.0.
- **Upstream.** This fork matches `msbelaid/PlugBrain` master at `3d771f3`. Keeping the habit code in
  its own module and behind `ChallengeSource` keeps merges from upstream easy.
