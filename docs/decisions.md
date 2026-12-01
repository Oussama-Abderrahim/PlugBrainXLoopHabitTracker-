# Decisions

The product choices behind Brain Enforcer, made with its user between 2026-11-28 and 2026-12-01,
and why. Read this before changing a rule: each one was asked and answered once. How the app works
is in [brain-enforcer.md](brain-enforcer.md), how to work on it in [development.md](development.md).

## The project

- **Personal, not published.** Fine-tuned to one person's habits, apps and phone (a Xiaomi). No
  releases, no store listing, no support. The README says so.
- **Icon: D+G, a brain inside the habit ring** (night navy, cyan, a gold spark), picked from two
  rounds of directions on the "Brain Enforcer icon directions" design canvas. The ring is the one
  the app's tiles and widgets draw. Vectors in `app/src/main/res/drawable/ic_launcher*.xml`, with a
  line-art monochrome version for themed icons; `assets/readme/brain-enforcer/icon.png` for the
  README.
- **Name: Brain Enforcer** (picked over Habit Enforcer, Scroll Toll and Deeds Before Feeds). On the
  phone and in the README; PlugBrain is credited under the name and in About.
- **App id `app.brainenforcer.android`** (debug builds add `.debug`), so it never clashes with
  PlugBrain on the phone; it was `app.plugbrain.android` until 2026-12-01, so builds from before
  are a separate app. The code keeps PlugBrain's `app.plugbrain.android` packages and namespace:
  renaming them would touch every file and break upstream merges.
- **Release builds for the phone**, signed with the throwaway key committed in the repo
  (`-PsignWithTestKey`): every session can build one that installs over the last and keeps the
  data. The key is public; fine for an app that's only sideloaded onto one phone.
- **Honor system.** The app trusts its user: 100 taps are 100 adhkar, a tick is the habit done. No
  anti-cheat, no pace checks. "I assume I'll never lie about a habit being done."
- **Built on PlugBrain** (GPL-3.0). The habit code lives in its own modules so upstream merges stay
  easy. Habits and their history come from Loop Habit Tracker's "Export as CSV".
- **Never commit personal data**: no Loop export, no check marks, no completion stats. The repo is
  public.

## The gate

| Decision | Why |
| --- | --- |
| Habits replace math at the gate; math only when no habit can be asked | The point of the fork: friction that builds a habit |
| The gate asks for **counters** only ("do a habit now") | They can be done on the spot. Habits done away from the phone (a prayer, the wird) earn time through ticks instead |
| **Another habit** switches to the next askable one, not done today first, keeping progress | "Once something is ticked, show something else" |
| Levels: each unlock +1, time away −1; same-level habits at random, pending first | Heavy use asks for longer habits |
| The unlock minutes no longer halve with each unlock | Replaced by the time bank |

## Time and money: limits, the time bank, the day

| Decision | Why |
| --- | --- |
| A **daily limit per app**, Digital Wellbeing style (default 15 min); heads-ups at 5 and 1 min left and every 20 min used | Asked for after the shared interval felt wrong |
| **One time bank** for all apps. Every finished habit, at the gate or ahead of time, adds its reward | "Do lots of habits in the morning and spend that time in the apps" |
| Banked minutes are **spent only at a gate**, on the app it gates | Not from the dashboard |
| The bank **empties when the day starts over** | Like the limits |
| **A tick earns the reward** (Habits tab, widgets, Today); an **untick takes the whole reward back**, below zero ("owed") if it was spent | A tick by mistake must be undoable and take the amount back |
| **Late ticks count** and earn. A time of day is a reminder; the gate only asks for a timed counter within it | "I'm most likely going to tick late" |
| **Limits are locked until tomorrow**: a change applies the next day, can be changed as often as wanted | No loosening a limit the moment it's reached |
| **Day start** configurable, whole hours 00:00 to 06:00, **also locked until tomorrow** | Otherwise moving it to "now" would start a fresh day and refill every limit |

## Habits

| Decision | Why |
| --- | --- |
| Two kinds: **counter** (done here) and **done, then ticked**; "timed" is an optional time of day on either | The three types the user described, generalized |
| **Every habit has a reward** (0–60 min, default 10); imported habits earn 10 until edited | "We get a reward from each habit if done, regardless of the type" |
| The four counted adhkar are presets (10/10/15/15 min, levels 0/0/1/1) until edited; a new install starts with them | The first gate habits |
| Full CRUD in the app; ids are stable (`loop:` + Loop name, or `habit:` + random), so a rename keeps history and widgets | "A proper CRUD of the habits" |
| **Tags** group habits in rows; stored as Loop's category; untagged habits group by Loop color | Modeled on how the user lays out habit widgets on the home screen |
| A Loop import **merges**: new habits and Loop's check marks come in, edits made here stay | Re-importing must not wipe the setup |

## Screens

- **Today is the first tab**: stats (done, earned, strength), habits as tiles in rows by tag (tap
  ticks, hold edits), then the status and time bank cards. The status card jumps to the top when
  blocking needs attention. Five tiles a row, three with a large font.
- **Habits** tab: the Loop-style history list (last 4 days) with New habit and Import.
- **Limits** tab: the two cards, daily limits, and setup (blocked apps, minimum difficulty, day
  start).
- **Widgets**: a 1×1 habit tile (tap flips done / not done) and a 2×1 time bank, plain RemoteViews.

## Open questions

- **Unblocking an app frees it at once**, which gets around the next-day lock. Make removing an app
  from the blocked list wait for tomorrow too? The catch: an app removed by mistake stays blocked
  until then. Not answered yet.
- **Old math wording** in onboarding and accessibility texts. Rewrite for habits? Not answered yet.
- **`master` or `main`.** The default branch is `master`; renaming it is a GitHub setting.
- **Gamification and habit health** (Habitica-style RPG, stats, "falling behind" notifications):
  ideas proposed on 2026-12-01, nothing chosen or built yet.

## Repository

- `master` is the default branch and holds everything. Work happens on
  `project/habit-enforcer-exploration-2fztwi` and `master` fast-forwards to it when asked.
