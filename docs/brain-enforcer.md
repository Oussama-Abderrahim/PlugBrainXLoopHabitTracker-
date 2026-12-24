# Brain Enforcer: PlugBrain × Loop Habit Tracker

The app was called Habit Enforcer while it was explored; it's now **Brain Enforcer**, in the README and on the phone (app id `app.brainenforcer.android`; the code keeps PlugBrain's `app.plugbrain.android` packages).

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

## What the app does

How each part works, from the user's side. The code map, commands and pitfalls are in
[development.md](development.md); the choices behind each rule, and the open questions, are in
[decisions.md](decisions.md).

### Daily limits, Digital Wellbeing style

Each blocked app has its own limits, set from the dashboard's **Daily limits** list:

- **Daily limit** (default 15 min): free use each day. 0 asks for a habit from the first open.
- Past it, the app's time comes from habits, through the time bank below. Each unlock raises the
  habit level, so heavy use gets harder habits. (Unlocks no longer give less and less time.)
- Everything starts over when the day does: at midnight, or at the time set in **New day starts
  at** (see below).
- **Locked for the day.** A new limit applies from tomorrow; today keeps the one it started with,
  so a limit can't be loosened the moment it's reached. It can be changed as often as wanted, and
  the list shows "60 min a day from tomorrow" until then. (`DayLocked` in `:blocking`.)

### When the day starts

**New day starts at** (Limits tab, under Your setup) moves the day's start from midnight to any hour
up to 06:00. App use, limits, unlocks, the time bank, the gate's counts and today's habits all start
over then, and a habit ticked at 01:30 with a 04:00 start counts for the day before (Isha, Qiyam).
Like a limit, a new start applies from tomorrow, or moving it to "now" would start a fresh day on
the spot. Every "what day is it" in the app goes through the `Clock` (`dayStart`, `today()`,
`startOfDay()`), which `MainApplication` keeps in sync with the setting.

The gate is owed whenever an app's use today (from Android's usage stats) reaches its limit plus
the minutes unlocked today, so nothing about it is saved: a restart or a killed service works it
out again. The rules live in `:blocking` (`AppLimit`, `LimitRules`, `BlockingEngine`); the limits
and today's unlocks in `datastore/AppLimitsDataManager`.

### The time bank

Every habit has a reward in minutes. Finishing it adds the reward to one bank for the day, shared
by all apps, whether it was done at a gate or ahead of time:

- **Earn ahead.** The dashboard's **Time bank** card shows today's balance, and **Earn time** opens
  the habit screen without any app. Do several habits in the morning, and their minutes wait in the
  bank.
- **Spend at a gate.** When an app is over its allowance and the bank isn't empty, the gate offers
  **Use banked time**: a slider picks how much goes to that app (up to all of it). Spending only
  happens at a gate, for the app it's gating.
- **Empty bank.** The gate asks for a habit. Its reward goes into the bank and straight out to that
  app when you unlock, so it works as before.
- **Ticks earn too.** A tick means the habit is done (the 100 counted, the pages read), so ticking
  any habit for today, in the Habits tab or from a widget, banks its reward, even when it's ticked
  after its time. Unticking it (a tick by mistake) takes the whole reward back, clears the day and
  starts its count at the gate over. If those minutes were spent already, the bank goes below zero
  ("owed"): the next habits pay them back before anything can be spent. Ticks on other days earn
  nothing. `HabitTicks` holds this rule.
- **Missed musts cost their reward**, below zero too: see [Missed musts](#missed-musts).
- **New day.** What's left in the bank is lost when the day starts over, like the apps' allowances.
  Minutes owed stay owed until habits pay them back.
- **A day that starts owing has shorter limits.** The debt carried into a day cuts every blocked
  app's limit by as much, all that day, even once habits pay it back: 25 minutes owed at the day
  start make a 60-minute limit 35, and a debt bigger than a limit leaves 0. Yesterday's misses,
  settled as the day starts, count in it (and a late tick that gives them back takes them out);
  today's cut tomorrow's limits. The time bank card says
  so ("Today started owing 25 minutes, so every app's limit is that much shorter until tomorrow").
  The bank keeps what the day started owing (`TimeBank.owedAtStart`), and `BlockingInputs` takes it
  off every limit with the victory buff or the boss's curse, so the gate, the service and the Limits
  tab all see the same limit.
- **At the gate, owed minutes come first.** A habit finished there pays back what's owed, and the
  sheet says so ("10 minutes paid back what the bank owed. 5 minutes banked.") and unlocks the app
  only with what's left; with nothing left, only **Stay focused** remains.
- **Use past the limit is paid, even late.** When the gate didn't come up (Android held the service
  back), an app can show 48 min used of 30. Those 18 minutes are charged once seen, the same day:
  taken from the bank, below zero ("owed") if it hasn't got them, and a toast says so ("YouTube went
  18 minutes past its limit. They're taken from the time bank."). The gate charges its app as it
  comes up, before the habit, so the habit pays them back first; opening Brain Enforcer charges
  every app. The app's allowance goes up to its use, so the same minutes aren't charged twice, and
  minutes then spent count from there: 10 more make 58. A minute past isn't charged, it's only the
  gate coming a moment late; nor is the use before an app was blocked. A day that ends before
  anything sees it lets it go. The journal writes each charge (`overuse_charged`).

When every habit that can be asked now is done today, only banked time opens the app (see
[How a block plays out](#how-a-block-plays-out)). `TimeBank` in `:blocking` holds the
rules (balance, deposit, withdraw); `AppLimitsRepository.spendOn` takes the minutes from the bank
and adds them to the app's allowance in one go, after charging what the app went past it
(`LimitRules.overdueMinutes`, `AppLimitsRepository.chargeOverdue`).

### Habits: three kinds, one setup

Every habit is one of two kinds, with an optional time of day, and a reward:

| Kind | Example | Done | At the gate |
| --- | --- | --- | --- |
| **On the counter** | 100 تسبيح | Here, a tap at a time, to a target | Yes: the "do a habit now" option |
| **Done, then ticked** | الورد, a prayer, pages read | Away from the phone, then ticked in the Habits tab or a widget | No: its reward waits in the time bank |

**Timed** isn't a third kind: either kind can have a time of day ("until 12:00", "09:00–11:30").
It's a reminder of when to do it, shown in the list, and the gate only asks for a timed counter in
it. For a must due every day or on set weekdays it's also a deadline: not done when it ends, it's
[missed](#missed-musts). A tick after it still counts and earns.

So the gate offers two things: spend banked time, earned by any habit, or do a counter now.

The setup (`HabitSetup`) is saved per habit in the tracker file. Until a habit is edited here, it
has a default: the four adhkar get their presets from `MyHabits`, every other habit is ticked once
done and earns 10 min. A new install, before any import, starts with the four adhkar.

### How often, and must or bonus

Each habit has a schedule (`HabitSchedule`), set under **How often** in the editor:

| Schedule | Kept in Loop's frequency as | Counted over |
| --- | --- | --- |
| Every day | 1/1 | the day |
| On set days of the week ("Mon, Thu") | days/7, and the days in the setup | each of its days |
| A few times a week (1 to 6) | n/7 | the calendar week, from the locale's first day |
| A few times a month (1 to 20) | n/30 | the calendar month |
| Any other frequency from Loop ("1 in 2 days") | as in Loop, kept as it is | the last days of its frequency |

On a given day a habit is **done** (ticked), **due**, **met** (its week or month already has all
it needs, counting only days ticked by hand, not Loop's automatic ticks) or **off** (not one of its
days, or skipped). Met and off habits rest: their Today tiles fade, they don't count in the day's
total, and the gate asks for the habits that are due first. They can still be ticked, and a
habit done anyway counts.

A habit is a **must** or a **bonus** (the editor's "A bonus, not a must"). A bonus earns its
reward like any habit, but missing it costs nothing: it's not in the day's "done" count (the bonus
habits done show apart, "done today, +2 bonus"), and the streaks and health to come won't count it
against you. Re-importing from Loop keeps the schedule set here.

### Health, streaks and the Brain

All three are worked out from the check marks each time (`habits/game`), never stored: an untick
takes back what its tick gave, and a Loop import counts from its first day. The game takes
nothing away: a miss only shows, in the habit's health and streak. The one cost is in the time
bank, for a must with a time of day ([Missed musts](#missed-musts)).

- **Health** (`HabitHealth`), a dot on each Today tile (and a word for TalkBack): **thriving**
  (green; Loop strength 80%+ and not falling), **steady** (no dot), **slipping** (amber; down 10
  points in a week, or 2 of the last 3 due days or periods missed) or **falling behind** (red; under
  40% and falling, or not done for a week, longer for a habit due less often).
- **Needs you**: a row at the top of Today with the habits still due today, bonuses too, that are
  falling behind or slipping, or whose week or month needs every day left. A must comes before a
  bonus as far behind.
- **Streaks** (`Streak`): a flame and a count on the tile from 2 in a row, in days, or in weeks or
  months for a habit counted in them. Days off and skipped days neither count nor break it. Every 7
  in a row earns a **shield** (2 at most), spent on the next miss instead of the streak.
- **XP** (`BrainGame`): a habit done gives 10 XP plus 10 per minute of its reward, a counter a
  fifth more. A **full row** (every must due in a row, at least 2) adds 20 XP a habit, a **perfect
  day** (every must due, at least 2) 200. XP is the damage of the boss fights; the Brain level is
  gone (it said nothing).

### Boss fights

The game is a fight against a boss named after the Trails series' foes (Sky, Crossbell, Cold Steel,
the arcs played). The engine is in `:habits` (`boss/`), worked out from the check marks like the
rest, so an untick takes back its hit.

- **No boss, no free minutes.** Between fights every blocked app has 0 minutes and nothing is
  charged as overdue: the gate offers **Pick a boss**, a habit for a few minutes, or Leave. Picking
  a boss starts the "session", so a phone left alone doesn't lose the flow.
- **The draft** (`Draft`, `BossDraftActivity`): three bosses a day (the same all day), at Minion,
  Champion and Titan, from the rank's tiers, each **weak to a random tag** of the musts. Each fight
  is 3, 5, 7 or 10 days, or **to Saturday** (the week starts Sunday). A boss beaten you lost to
  comes back as a **rematch**, paying half as much again.
- **Health** (`FightGame.healthFor`): the average daily damage of the 28 days before × the days ×
  80% (Minion), 100% (Champion) or 125% (Titan), to the nearest 50; 1,000 a day before any history,
  300 at least.
- **Hits** (`FightGame.state`): a habit done hits for its XP, doubled on the weak spot; a cleared
  row is a **critical** (its XP × 2); a perfect day the **ultimate** (400), and the next day's
  misses don't heal (**staggered**). A daily must missed **heals** the boss by its XP once the day
  is over, unless a streak's shield took the miss.
- **The end**: the boss falls at 0 health, or **escapes** the morning after its last day.
  Settled on a tick, when the app opens, and when the draft opens (`BossRepository.settle`).
- **Coins** (`Coins`): the prize is 20, 30 or 45 a day (Minion, Champion, Titan); a rematch won
  also pays back the debt that boss left. A boss that escapes leaves a **debt**: the prize × the
  health it had left. Rows cleared during a fight pay 2 and perfect days 10, won or lost.
- **Level and rank** (`Ladder`): the level is the bosses beaten (a Titan counts 2), from 0. **Three
  losses in a row** take a level away. The rank follows the level: Rank and file (0–3), Enforcer
  (4–9), Anguis (10 and up), and sets the bosses drafted.
- **On screen**: the boss card on Today (health, days left, today's damage, the level, coins and
  perfect days in a row) opens the fight page, every day's hits and heals; a tap on the portrait
  gives the boss a picture from the gallery, kept on the phone only (`BossPictures`, 384 px WebP),
  never in the repository. The health widget shows the boss's health left, or "Pick a boss". A
  boss beaten or escaped, and a level won or lost, say so in a toast and go in the journal
  (`fight_started`, `fight_won`, `fight_lost`, `level_up`, `level_down`).
- **Victory buff and curse** (`Stakes`): a win adds 5 minutes to every blocked app's limit, 10
  after a Titan, for the 7 days after it; a loss takes 5 off for the 7 days after the boss escapes.
  The newest replaces the last; a raid leaves neither. Only while a fight is on: between fights the
  limits are 0 anyway. The boss card and the fight page say which is on and for how long.
- **The wager**: the draft offers to stake one blocked app on the fight. Lost, that app is closed
  all the next day, the morning the boss escapes: limit 0, its unlocks ignored, no habit or banked
  time opens it (the gate says so and only offers Leave), and nothing is charged as overdue. Kept
  apart from the fight's text (`boss_wager`, then `boss_closed_app`/`boss_closed_day`), so blocking
  reads it without the habits module. The gate settles a fight over before anything else, so the
  wager's app can't slip through before the app is opened.
- **The shop** (`Shop`, `ShopRepository`, `ShopActivity`), from the boss card's Shop button and the
  fight page. Closed while the coins or the time bank owe. Everything bought is kept
  (`shop_purchases`, a line each) and comes off the coins for good:
  - **Treats, on honor**: the app takes the coins, the treat is the player's to go and get. The
    first menu (coffee out 80, sweet treat 120, movie night 250, gaming evening 300, cheat meal 400,
    new book 500, day trip 1,200, new game 1,500) can be changed, added to or emptied (`shop_menu`).
  - **Shield** (120): one more shield on a habit's streak, up to the 2 it can hold, saved in the
    tracker file as a `Shield` line with its day, so the streak takes it from that day on, that
    day's miss included, and the fight's heals see it too.
  - **Skip pass** (150): a must still due today, or missed today or last night, marked skipped,
  through `HabitTicks`; the only way to skip a day: no miss, its
    minutes back if it was charged, the streak kept.
  - **Free night** (200): one blocked app without a limit tonight, 19:00 to 23:00, until 22:00 to
    buy, one a night. Its use in those hours doesn't count against the limit afterwards, nor is it
    charged as overdue.
  - **Double bank day** (250): tomorrow, every habit banks twice its reward, at the gate and on a
    tick (`TimeBankAccess.reward`); misses still cost their own reward. One a day.
- What fights and the shop do to blocking is read in one place (`BlockingInputs`), by the service,
  the time bank and the Limits screen alike.
- **The monthly raid** (`Raids`): a boss from the top tier open to the rank, fought all month
  alongside the fights: every hit and heal counts on both, fight or no fight. Its health is the
  average day's damage × the days of the month (the first raid starts the day it's made, with the
  days left). Started once the game has begun, one a month, never last month's boss again. Beaten,
  it pays 300 coins and two levels (rows and perfect days already pay in the fights); lost, nothing.
  Kept as `boss_raid`, settled with the fights, shown as a line under the boss on Today and the
  fight page, and in the journal (`raid_started`, `raid_won`, `raid_lost`).
- **The trophy wall** (`TrophiesActivity`), from the fight page and the records: a card for each
  boss and raid beaten, the newest first, with its picture, when, the coins and the days to spare.
- **Records** (`Records`): twelve achievements with bronze, silver and gold, counted from the day
  the game started (`boss_game_start`, the first fight's first day), so years of Loop history
  don't hand out gold at once: Slayer (bosses beaten 10, 25, 50), Titan hunter (1, 5, 15), Raider
  (raids won 1, 3, 6), Comeback (wins right after a loss 1, 5, 10), Clean finish (2 or more days to
  spare 3, 10, 25), Weak spot (habits on a weak spot 50, 200, 500, kept with each result), Perfectionist
  (perfect days 10, 50, 150), Unbroken (the longest streak on one habit 30, 100, 365), Saved by the
  shield (misses a shield took 5, 20, 50), Saver (the most coins held at once 500, 1,500, 4,000),
  On the up (months with more musts kept than the month before 1, 3, 6) and No debt (weeks whose
  days all ended with the bank at zero or more 4, 12, 26, from the journal's `bank_end`).

### Today: the first screen

The main screen has three tabs: **Today** (first), **Habits** and **Limits**. Today is the day in
the game; Habits, the day's habits.

- **Today**: the boss card (health, days left, today's damage, the app wagered; a tap opens the
  fight page), the month's raid, then a card for the player (level, rank, coins, perfect days in a
  row, the buff or curse on) with **Shop**, **Trophies** and **Records**. Then the stats: the musts
  done today out of the ones due today (and the bonus habits done), the minutes they earned, and
  habit strength (the average Loop score); a tap opens the records. Then the habits that need you,
  in a line that goes to the Habits tab, and the two cards of the Limits screen, the blocking status
  and the time bank. When blocking needs the user (paused, a permission, or no app chosen) or shows
  a notice, its card comes first. In Ramadan its card comes first of all, and the month before, after
  the stats ([Ramadan](#ramadan)); from Thursday evening, the week's review is a card to open until
  it's read.
- **Habits**: today's habits as tiles, five to a row (three with a large system font), each like
  its widget: the score ring in its color and a tick once done, faded when it rests today. The ones
  that need you come first. A tap ticks or unticks today (with the reward going in or back out of
  the bank); holding a tile opens the habit's page, with Edit. A missed must shows a red ✗ and what
  it cost ("Missed, −10 min"); a tap on it ticks it as done in time, only ticked late: the minutes
  come back, and it earns its reward.
- **Rows by tag**: each tag is a titled row, in the order of its first habit in the list. Habits
  without a tag are grouped by Loop color. The tag is set in the editor (with the tags in use
  offered as suggestions) and saved as Loop's category, which a Loop import doesn't overwrite.
- **The quick shop**: a must missed today gets a card at the top of the Habits tab, with what it
  cost and two passes to save it: a **skip pass** (150), which gives the minutes back, keeps the
  streak and stops the boss's heal, and a **shield** (120), which keeps the streak and stops the
  heal. Both can be bought while the bank's only debt is the one this miss left; anything else
  waits for the shop to open. The miss's notification has the skip pass too. Yesterday's misses
  get a card each with the skip pass only: a shield bought today guards the streak from today on.
- The clock and the + at the top of the Habits tab open **Past days** and the editor.

### Past days: the tracker, with add, edit and delete

**Past days**, from the Habits tab, is the tracker, like Loop's main list, for the last few days.
Each habit shows in its Loop color with its score ring, how it's done, what it earns and when
("×100 · +10 min · until 12:00 · 3× a week · bonus"), and its last 4 days; a tap marks a day done,
or not done again (a no from Loop, or a skip, counts as not done). A tap never skips: skipping
takes a skip pass from the shop.

- A tap on a habit's name opens its page, with **Edit** at the top.
- **New habit** (the button at the bottom) and Edit open the editor: name, Loop
  color, kind, the phrase and count of a counter (or what to do, for a habit ticked once done), the
  schedule and whether it's a bonus, the time of day, and the reward (0 to 60 min). Editing keeps the habit's id, so
  renaming it keeps its history and widgets. **Delete** (with a confirmation) removes the habit
  and its check marks.
- **Import** (empty state, or the download icon): pick the zip from Loop's *Settings → Export as
  CSV*. Habits.csv brings the habits (archived ones are kept but hidden), Checkmarks.csv every day's
  check marks. An import merges (`Tracker.mergedWith`): Loop's new habits are added, its check marks
  win on the days it has one, and habits made or edited here keep their name, color, place and
  setup.
- **Scores** use Loop's own formula (`HabitScore`, from Loop's ScoreList); on a real export they
  match Loop's Scores.csv to every decimal it writes.
- **Saved** as a small text file in the app's private storage (`TrackerCodec`, `TrackerRepository`),
  no database needed; written next to the file first, and an unreadable file is kept aside.
- **Linked with the gate**: finishing a habit at the gate ticks it in the tracker, and a habit
  ticked in the tracker today counts as done for the gate (so a prayer ticked by hand isn't asked).
  Both use the same id: `loop:` + the Loop name for an imported habit, `habit:` + a random id for
  one made here.
- Numerical habits show their amounts; entering amounts stays in Loop for now.

### A page per habit, and the Brain report

Both are worked out from the check marks and the journal each time they open (`habits/stats`).

- **A habit's page** (`HabitReport`, `ui/habitpage`), from a held Today tile or a habit's name in
  the Habits tab: its health, schedule and whether it's a must; its strength, current and best
  streak, and shields; its strength over the last 13 weeks as a small line; those weeks as a
  calendar (done, missed, not due or skipped, and today until it's done; a week or month still
  running isn't missed yet), with a line under it naming the weekday it slips on when one stands
  out (kept 15 points less than the habit overall, with 2 misses or more; day-by-day habits only);
  and two rows: how many times it was done since its first check mark, and the minutes it earned
  (and lost to misses).
- **The records** (`BrainReport`, `Records`, `ui/report`), once the Brain report, from Today's
  stats: the achievements first, with the way to the trophy wall, then a week or a month, back to
  the first check mark. Two tiles: the musts kept of the ones due (in weeks or months for a habit
  counted in them, in the period where its week or month ends), and the mean strength with its
  change. Then four rows: perfect days, the minutes earned (and lost to misses), the time in the
  blocked apps (the days already over) and the gates walked away from of the ones shown. Then the
  habits that grew stronger and weaker the most (up to 3 each), each with the points it gained or
  lost. When the journal began during the period, it says from when. Under the period, whether
  it's ahead of the one before, on the share of musts kept.

### Days away, and the comeback week

Travel and holidays make habits hard. The plane at the top of Today and the Habits tab opens **Days
away**, to set a stretch ahead, or after the fact up to two weeks back, for a trip not set in time;
two months at most. While away, a card says until when, with **I'm back** to end it today.

- **The penalties stay.** A must missed away is marked ✗, costs its minutes from the time bank and
  heals the boss, as any day.
- **Streaks wait.** A day away not done neither counts nor breaks a streak, and a week or month
  short with days away in it doesn't either. Strength (the score) stays as it was on those days, as
  on a skipped day, and the habit isn't taken as dropped for its health. Perfect days in a row wait
  too. A habit done away counts, as any day.
- **Set after the fact**, the streaks the trip broke come back as they were: everything is worked
  out from the check marks and the days away each time. The minutes already lost stay lost.
- **The comeback week**, the seven days after: each habit has one missed day (or week) to spare,
  which doesn't break its streak, a chance to get going again. And a card on Today asks for three
  days at the pace kept before leaving (the share of musts done in the four weeks before, days away
  left out), with a bar of the three, what today needs, and the streaks that waited. The first day
  says to start with the easiest habit; the third day at pace says "Back on pace", as a toast too.
- **Welcome back**: on the first or second day back, a notification says how long you were away,
  which streaks waited, and what the week asks.
- `Away`, `Comeback` (`habits/away`) hold the rules, `HabitHistory` makes days away and the
  comeback's spare day wait, `AwayRepository` saves the stretches in the tracker's file (`Away`
  lines), and the journal writes `away_set`, `away_removed`, `away_back` and `back_on_pace`.

### The Thursday review

Every Thursday at 20:00 the week in review comes as a notification, "Musts kept: 82%, up from 70%.
One to rescue: Walk.", and as a card on Today until it's opened, for two days at most. The records
have a button to it any time. Its week is the seven days to Thursday, from Friday, so the weekend
starts with it read.

- **The week against the one before**, on the musts kept, then the records' two tiles.
- **What went well**, up to three: a boss or the raid beaten, more musts kept than the week before
  (5 points or more), perfect days, the longest streak going (a week or more), the habit that grew
  strongest, less time in the blocked apps (when the journal covers both weeks).
- **The fights** settled that week, won or lost, with their coins.
- **One to rescue**: the must missed most, twice at least, the weakest of those missed as often,
  with a change to make it easier to keep, made only with a tap: an hour more for its time of day,
  a quarter off a counter's count (never a dhikr's set count, 33 or 100), five days a week for a
  daily one, or a time less for one counted in weeks or months. **Open its page** goes to the habit.
- **The week's numbers**: the records' four rows.

`WeeklyReview` (`habits/stats`) works it out with the records' rules (`BrainReport.over`, any seven
days); `ReviewRepository` tells it once and marks it read (`review_sent`, `review_seen` in DataStore,
`review_sent`, `review_opened` and `review_fix` in the journal).

### Ramadan

A habit can be **only in Ramadan** (the editor's switch under "A bonus, not a must"): out of its
season it's hidden from Today and the gate, never due and never missed, and its streak and strength
wait for the next one, the days out of season leaving its score as it was, as skipped days do.

| Season | Its days | For |
| --- | --- | --- |
| Ramadan's days | the 1st to the last | fasting, a juz a day |
| Ramadan's nights | the eve of the 1st to the eve of the last day | tarawih |
| The last ten nights | the eve of the 21st to the eve of the last day | qiyam, Laylat al-Qadr |

- **The dates** come from the Umm al-Qura calendar that Java knows (`HijrahDate`): Ramadan 1448
  starts on Monday 8 February 2027 and has 29 days. Where the month starts with the moon seen
  locally, a day later some years, its card's **Starts a day off here?** moves it a day either way,
  until its 2nd day (saved in the tracker's file, a `Ramadan` line).
- **Its card on Today**, from a month before: how many days to go and the day it starts, then
  "Ramadan · day 12 of 29", and the last ten nights once they come.
- **Ramadan's habits in one tap**, in a row of their own (رمضان): 🌙 الصيام and 📖 جزء من القرآن on its
  days, 🕌 التراويح on its nights, 🌌 قيام العشر الأواخر on the last ten, all musts, and 💝 الصدقة as a
  bonus. Added once each; edited, or deleted, like any other.
- **Coins count twice** all month: a boss beaten, or the raid, settled in Ramadan pays double; a
  debt doesn't.
- `Ramadan`, `Season` and `RamadanPack` are in `habits/season`; `HabitSetup.season` and
  `HabitSchedule.season` make a habit due only then, so misses, streaks, reminders and the fight all
  follow.

### Home-screen widgets

Loop's widgets can only tick Loop's own copy of a habit, so the app has its own, drawn from the
tracker:

- **Habit** (1×1, like Loop's check widget): the habit's score as a ring in its Loop color, filled
  with a tick once done today. A tap ticks or unticks today, through `HabitTicks`, so the gate's
  habits bank their reward. Adding one opens a picker of the tracker's yes/no habits, which also
  says what each gate habit earns. If its habit disappears after an import, the widget asks for
  another one. A dot in its corner shows the habit's health, unless it's steady. A missed must shows
  a red ✗, and a tap ticks it late.
- **Habit health** (2×2): today's musts done of the ones due as a ring ("7/16"), the bonus habits
  done ("+2 bonus", by the boss's health left, or "Pick a boss" between fights), and up to three habits that need you, bonuses too, with
  their health dots (as in Today's Needs you row). A tap
  opens the app.
- **Time bank** (2×1): today's banked minutes, which open the app, and a "+" that opens Earn time.

They're plain `RemoteViews` (`widgets/`), with no extra library. They redraw on every change to the
tracker or the bank while the app runs, and again just after the day starts (an inexact alarm, so the
first minutes of a day can still show yesterday). The taps go to a receiver other apps can't call.
A tick that fills a row, makes the day perfect or brings the boss down says so in a toast, as in the app.

### Reminders

Off until turned on in **Limits tab → Reminders**, which asks for Android's permission to notify
(Android 13+). The rules are `ReminderPlanner` (`reminders/`), tested without Android:

- **Evening check-in** at a time picked (17:00 to 23:00, default 21:00): "3 left today" and the
  musts left, the ones falling behind or slipping first, with a **✓ button** for each of the first
  three. With a streak of 7 or more at stake, the title says so: "الورد الأول, 21 days in a row:
  keep it tonight". It comes at its time even in the quiet hours, once a day, and not at all when
  nothing is left.
- **Before a time of day ends**: half an hour before a habit's time of day closes, if it's not
  done ("نافلة الضحى ends in 30 minutes"), with **Done** and **Mute for a week** (the mute ends on
  its own; the sheet doesn't list them). For a must it can
  miss, it says what missing it costs.
- **When a must is missed**: as its time of day ends ("الفجر missed: −10 min"), in place of the
  nudge, with **Done**: done but not ticked, its minutes come back. It doesn't count in the day's cap, and makes no
  sound in the quiet hours.
- **When a habit slips**: once the quiet hours end, the habit falling behind or slipping the most,
  with the same buttons. One a day, and the same habit once a week at most unless it gets worse.
- **At most 2 a day** (1 to 5; the user picked 2), one kept for the check-in until it has come,
  and **quiet hours**, fixed from 23:00 to 07:00, with nothing but the check-in (the sheet says so
  in a line; there's nothing to set).
- **Left today** means a must due and not done: every day for a daily habit, and only when its
  week or month needs every day left for a weekly or monthly one. Bonus habits never come up, nor
  muted ones: a habit for a week from its reminder, a whole tag from the sheet ("Remind me about").

Done goes through `HabitTicks.done`, like a widget's tick but never an untick: the reward is banked
and the tick is written down with the source `notification`. The check-in loses a habit as soon as
it's done anywhere, and a nudge goes once its habit is done. Reminders come on an inexact alarm,
which needs no permission: one can come a few minutes late, and counts the minutes really left.
The journal writes each one shown (`reminder_sent`), held back by the cap or the quiet hours
(`reminder_held`), tapped (`reminder_opened`), muted, and every change of the settings
(`reminders_set`).

### Missed musts

Every must left undone costs its reward from the time bank, below zero if the bank hasn't got it:

- **With a time of day**, due every day or on set weekdays, it's **missed** as that time ends.
- **Without one**, as its day ends: at the day start, yesterday's undone musts are missed together.
- **Due a few times a week or month**, as its week or month ends, once for each time it's short: a
  gym 3 times a week done once costs its reward twice on Monday morning (or the first day of the
  user's week). A day skipped in it counts as a time done.

A must missed on a day is marked not done (Loop's ✗, the third state besides done and not yet); a
week or month short marks no day, as which one it missed isn't known. Bonus habits are never
missed, nor ones with another of Loop's frequencies (every other day, 3 in 10), whose days roll on
with no end to settle.

| Then | The minutes | The day |
| --- | --- | --- |
| **Ticked later** (any tick: Today, a widget, the Habits tab, the notification) | Counts as done in time, forgotten only: the minutes come back, and it earns its reward | Done |
| **Skipped** (a skip pass, from the quick shop, its notification or the shop) | The minutes come back | A day off: neither counts nor breaks the streak |
| **Unticked** again | Missed again | Not done |

- **When it's settled**: the reminders' alarm comes as each time of day ends, and at the day start,
  reminders on or not; then after every tick, when the app starts and each time it's opened. An
  inexact alarm, so a miss can come a few minutes late.
- **Told**: a must whose time of day ended gets a notification of its own, with Done and a skip
  pass; several missed as the day ended get one for all ("3 musts missed yesterday: −40 min", with
  their names), which opens the Habits tab. The evening check-in says what the musts left would
  cost ("Missed, they cost 30 minutes").
- **Saved the day after**: yesterday's misses keep a card on the Habits tab all day, with a skip
  pass, and a tick in Past days still gives their minutes back.
- **Nothing before the first look** is charged: not Loop's history, nor a time of day moved to one
  already over. Only today and yesterday are settled.
- **A time of day across the day start** (قيام الليل, 23:00–05:00) counts for the day it starts in.
- **Where it shows**: the ✗ on the tile and the widget, Today's earned stat, the time bank going
  below zero ("owed"), the report's **Lost to missed musts** and the same row on the habit's page.
  The journal writes `habit_missed` and `miss_excused`.
- The rules are `Misses` and `MissLedger` (`habits/misses`), tested without Android; `MissedHabits`
  (`repository/`) marks the day, moves the minutes and keeps the ledger in DataStore. A week or
  month short is a `period` line in the ledger, with how many times it's short.

### Heads-ups before the gate

Toasts over the app in use, like Digital Wellbeing's: **"YouTube: 5 minutes left"** and **"…1
minute left"** before its gate, and **"YouTube: 40 minutes today"** every 20 minutes of use. Each
shows once; opening an app already inside the 5 minutes says how many are left; nothing shows right
after an unlock (its sheet just gave the minutes), and the 5/1 minute warnings count down again for
the unlocked minutes. The background check wakes at the next warning, not only at the gate. The
defaults are `UsageWarnings` in `:blocking`, ready for a settings screen.

### The day journal, the export and the daily backup

Everything that happens is appended to `journal.csv` in the app's files, one line each, so stats
can be worked out later from what happened rather than from where things ended up: every tick,
untick and other mark (with its day, the minutes it moved and where it was made: Today, a widget,
the Habits tab, the gate), each gate (shown, the habit asked, how long the counter took, unlocked
with a habit or banked minutes, or walked away from), every minute deposited, taken back or
spent, the heads-ups, and every settings change and habit edit. Columns: `time` (local, with its
UTC offset), `day` (the app's day), `event`, `habit`, `app`, `value`, `source`, `detail`. The events
and what their value means are `JournalEvent` in `:habits`.

Once a day ends, `DayClose` adds that day's numbers from Android's usage events: each app's
foreground time and opens, the screen's time on, how often it turned on and was unlocked, and the
time bank the day ended with. Android keeps those events for about a week, so
the first run filled in the days it still had. It runs the first time the blocking service sees a
window on a new day, and when the app starts.

**Limits tab → Your data**: *Export now* writes a zip (`journal.csv`, `habits.csv`,
`checkmarks.csv`, `settings.csv`, `apps.csv` with app names, the `tracker.csv` save file, and a
README explaining them). *Daily backup* writes the same zip to a folder picked once, replaced every
day, so the data outlives an uninstall.

### How a block plays out

1. A blocked app reaches its allowance for today, so `MathLockService` opens `ChallengeActivity` for
   that app.
2. `HabitChallengeRepository` reads today's progress and the time of day, then `HabitPicker`
   chooses among the counters (habits ticked once done are never asked at the gate):
   - **Not done today.** A habit done today (at the gate, ticked, or not due today) doesn't come
     back the same day.
   - **Time slots.** A habit with a time slot (a نافلة prayer) is only asked inside it. While the
     slot is open, it comes first.
   - **Random.** Picks at random, and never the same habit twice in a row when there's another.
   - **None left.** When every habit that can be asked now is done, the gate says so and offers
     only **Use banked time** and **Leave App** (`NoHabitScreen`). With the bank empty, the app
     stays closed until another habit's time slot opens or the day starts over.
3. Each tap or volume press counts one step, and the progress is saved right away. Leave at 60/100,
   and the next block resumes at 60. The card shows what the habit earns ("Earns 15 min").
4. **Another habit** switches to the next one that can be asked now and isn't done today. The
   progress of the one left is kept, so switching back resumes it.
5. When the target is reached, the habit is ticked in the tracker and its reward is banked. The
   sheet then offers to stay focused or unlock the app for the reward, which gives only that app
   its minutes.
6. Instead of a habit, **Use banked time** unlocks the app with minutes earned earlier.

### When the gate comes late or never

- **Xiaomi (MIUI, HyperOS)** has its own permission, "Display pop-up windows while running in the
  background", that stops the gate from opening even with "display over other apps". The dashboard
  shows a notice that opens Xiaomi's permission page while it's off.
- **The service stopped**: when PlugBrain's process dies (a crash, or Xiaomi closing it overnight or
  on "clear all"), Android stops the accessibility service and often doesn't start it again, so no
  gate opens until it's turned off and on in Accessibility, or the app is updated. The service now
  logs errors instead of crashing, and the dashboard shows "Android stopped PlugBrain's blocking"
  when the service is on but not running.
- **A notification says so** (`watch/BlockingWatch`), once there are apps to block: "Brain
  Enforcer stopped blocking", with what to do and an **Open Accessibility** button, in its own
  channel, *Blocking stopped*. It looks when the app is opened, at 09:00 and 15:00, with every
  reminders' alarm, and two minutes after the service lets go, the phone starts or the app is
  updated (Android often brings the service back by itself in that time). It tells **once in the
  morning and once in the afternoon at most** (`StoppedAlerts`), never in the quiet hours, whether
  reminders are on or not, and the notice goes as soon as the service runs again. The journal
  writes each notice (`blocking_stopped`) and each start of the service (`service_started`), to
  see how often Android stops it. A process force-stopped runs nothing, no alarm included, until
  it's opened: Autostart is what keeps that from happening.
- **About** (Limits tab) says whether the app runs as it should: a row each for the blocking
  service (on and running, off, or on but stopped by Android), usage access, display over other
  apps, notifications, the battery exemption and, on a Xiaomi that blocks it, background pop-ups.
  What's missing stands out and opens its setting; then the version and the credit to PlugBrain.
- **The minutes aren't lost**: use past the limit while the gate was away is taken from the time
  bank once the gate or the app sees it, the same day (see [The time bank](#the-time-bank)).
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

- **YES_NO** (الفجر, الورد الأول…) → `Confirm`: one deliberate tap once it's done.
- **NUMERICAL, AT_LEAST N** (a tasbih of 100) → `Counter(target = N)`.
- **NUMERICAL, AT_MOST** (limits like "≤ 2 coffees") → skipped. There's nothing to *do*.
- **Archived** → skipped.
- **Category** → the habit's tag (its row on Today).

Habits like *No bread before 12* are "avoid" habits. They map to a Confirm, ticked once done; give
them a reward of 0 in the editor, or delete them, if they shouldn't earn time.

**Writing completions back into Loop is possible.** Loop's own `.db` importer merges by `uuid`
(`LoopDBImporter`). So a later version can add the gate completions to your backup and hand it back
to Loop to import. The HabitBull CSV importer isn't suitable for this: it always creates new habits.

## The gate's habits, from the Loop export

The export (Loop's "Export as CSV", 2026-11-29) has 21 daily yes/no habits, in four colors:

| Color in Loop | Habits | Fit as a gate |
| --- | --- | --- |
| Green | the five prayers at the masjid, الورد الأول / الثاني | Confirmations. Prayers depend on being at the masjid, so they make poor gates. |
| Orange | three "no bread" habits; نافلة الضحى / الظهر / المغرب / العشاء, قيام الليل | The نوافل fit, each in its time slot. "Avoid" habits don't. |
| Olive | أذكار الصباح / المساء | Good later, as a read-through task in the morning and evening slots. |
| Blue | وحده لا شريك له, سبحان الله وبحمده, أستغفر الله العظيم, الصلاة على النبي | The best fit: done on the spot, on a counter. |

What the CSV doesn't have: counts (they're all yes/no in Loop) and reminder times. Those are set in the app's habit editor.

The four counted adhkar come preset as counters (until edited):

| Habit | Task | Reward |
| --- | --- | --- |
| 📿 سبحان الله وبحمده | Counter ×100 | 10 min |
| 📿 الصلاة على النبي | Counter ×100 («اللهم صل وسلم على نبينا محمد») | 10 min |
| 📿 أستغفر الله العظيم | Counter ×100 of the full phrase | 15 min |
| 📿 وحده لا شريك له | Counter ×100 of the full tahlil | 15 min |

Every other habit from the export is ticked once done and earns 10 min, until set up otherwise in
the editor. Ids are `loop:` + the exact Loop name, checked against the export, so completions can go
back to the same Loop habits later.

## Checks

See [development.md](development.md#checks): every unit test and every screenshot passes, and
screenshots are recorded for every new screen.

The instrumented tests (`app/src/androidTest`, they need an emulator) set a 1-minute limit and a
3-tap test habit, and unlock by doing it. They compile in the full check but haven't been run on an
emulator since the rewrite.

`MissingTranslation` is off in `lint.xml`: new strings start in English and the other languages
catch up later.

## Next steps (suggested order)

1. **Run the instrumented tests** on an emulator and fix what the rewrite for habits missed.
2. **Import from the `.db` backup.** Habits are now made, set up and saved in the app; the `.db`
   would bring Loop's stable `uuid`s in place of names.
3. **Prayer-time slots.** Work out each نافلة's slot from the day's prayer times (e.g. the Adhan
   library) for a city typed once, in place of fixed times. قيام الليل crosses midnight, so its
   "day" has to end at Fajr rather than at midnight.
4. **Onboarding.** Ask for daily limits in onboarding (it now ends with choosing the apps).
5. **Arabic strings.** The other languages are PlugBrain's translations; strings new or reworded
   here are English only for now.
6. **Task polish.** An optional full-screen dark "energy saver" counter, like your second
   screenshot. Hold-to-confirm for `Confirm` tasks.
7. **Write-back to Loop** through the `.db` merge described above, so check marks made here (by
   hand or at the gate) reach Loop. Until then, a re-import keeps them only on days Loop has no mark.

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
