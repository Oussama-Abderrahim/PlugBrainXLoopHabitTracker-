# Decisions

The product choices behind Brain Enforcer, made with its user between 2026-11-28 and 2026-12-07,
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
| Habits replace math at the gate; the math challenge is removed (2026-12-07) | The point of the fork: friction that builds a habit |
| A habit done today is **never asked again** that day, at the gate or by Another habit, earning ahead included | "Don't show a habit already done" |
| With **no habit left** to ask, the gate offers only banked time or Leave; with an empty bank the app stays closed until a time slot opens or the day starts over | No math fallback, and no free unlock either |
| The gate asks for **counters** only ("do a habit now") | They can be done on the spot. Habits done away from the phone (a prayer, the wird) earn time through ticks instead |
| **Another habit** switches to the next askable one not done today, keeping progress | "Once something is ticked, show something else" |
| **No levels**: habits not done today at random, open time slots first (levels, the minimum difficulty and the block interval removed 2026-12-07) | "Levels don't make sense anymore now with custom habits" |
| The unlock minutes no longer halve with each unlock | Replaced by the time bank |

## Time and money: limits, the time bank, the day

| Decision | Why |
| --- | --- |
| A **daily limit per app**, Digital Wellbeing style (default 15 min); heads-ups at 5 and 1 min left and every 20 min used | Asked for after the shared interval felt wrong |
| **One time bank** for all apps. Every finished habit, at the gate or ahead of time, adds its reward | "Do lots of habits in the morning and spend that time in the apps" |
| Banked minutes are **spent only at a gate**, on the app it gates | Not from the dashboard |
| The bank **empties when the day starts over**; minutes owed stay owed | Like the limits; a debt that vanished overnight would cost nothing |
| **A tick earns the reward** (Habits tab, widgets, Today); an **untick takes the whole reward back**, below zero ("owed") if it was spent | A tick by mistake must be undoable and take the amount back |
| **Late ticks count** and earn. A time of day is a reminder; the gate only asks for a timed counter within it. For a must due day by day it's also a deadline (see Misses) | "I'm most likely going to tick late" |
| **Use past the limit is charged when seen**, the same day: from the bank, into debt if short; the gate charges its app before the habit, opening the app charges all. A minute past is the gate's delay and free; use before an app was blocked is never charged | "I'd see 48mn out of 30mn… I actually owed 18mn already" when the gate didn't come up |
| **Limits are locked until tomorrow**: a change applies the next day, can be changed as often as wanted | No loosening a limit the moment it's reached |
| **Day start** configurable, whole hours 00:00 to 06:00, **also locked until tomorrow** | Otherwise moving it to "now" would start a fresh day and refill every limit |

## Habits

| Decision | Why |
| --- | --- |
| Two kinds: **counter** (done here) and **done, then ticked**; "timed" is an optional time of day on either | The three types the user described, generalized |
| **Every habit has a reward** (0–60 min, default 10); imported habits earn 10 until edited | "We get a reward from each habit if done, regardless of the type" |
| The four counted adhkar are presets (10/10/15/15 min) until edited; a new install starts with them | The first gate habits |
| Full CRUD in the app; ids are stable (`loop:` + Loop name, or `habit:` + random), so a rename keeps history and widgets | "A proper CRUD of the habits" |
| **Tags** group habits in rows; stored as Loop's category; untagged habits group by Loop color | Modeled on how the user lays out habit widgets on the home screen |
| A Loop import **merges**: new habits and Loop's check marks come in, edits made here stay | Re-importing must not wipe the setup |

## Level Two: the game, health, reminders and stats

Picked on 2026-12-02 from the "Level Two" options: the day journal (F1), habit schedules (F2),
notifications (F3), habit health (H1), falling-behind nudges (H2), a page per habit (H3), the Brain
report (H4), the health widget (H7), XP and a Brain level (G1), and streaks, combos and shields
(G2). Built in five stages, each released to the phone.

| Decision | Why |
| --- | --- |
| ~~No stakes~~, revised below: the game takes nothing away, but a missed must with a time of day costs its minutes | "No stakes, but it'll show in the habit health & streaks", then the malus idea |
| Habits are **musts or bonus**. Bonus habits earn XP and minutes, and stay out of the day's count, full rows and perfect days | "There are habits that are mandatory, others strictly a plus" |
| **Needs you** and the health widget include bonus habits (musts first when as far behind); the widget shows the bonuses done | "Include the bonus here too, not just musts" (2026-12-07) |
| **No loot, no shop.** XP only levels up the Brain; it's never spent | "We won't [do] loots and shops" |
| **At most 2 nudges a day** by default (1 to 5 in the sheet), quiet hours **fixed** at 23:00–07:00, and the evening check-in kept aside within that | "Let's do 2"; the quiet hours' sliders were dropped in the cleanup (2026-12-07) |
| **Weekly and monthly habits** ("3× a week", "2× a month") and set weekdays, besides Loop's "n in m days" | "We should add at least a weekly habit, or maybe even monthly" |
| The game is **worked out from the check marks** each time, never stored | An untick takes back what its tick gave, and a Loop import counts from its first day |
| **Collect every stat we can, and export it**: a journal that only grows, an app's time and the screen's each day, a zip export and a daily backup | "Make sure we collect all the stats we can and save them (or even export) for later tasks, as I'm using the app already actively" |

## Misses, the Brain's start, battery

Asked on 2026-12-07: "add malus in form of debt or taking down some time from the bank, when you miss
a habit marked mandatory and that has a time limit (a 3rd state of missed automatically)", "don't add
it blindly on top", and "ideally I'd start around level 10 now".

| Decision | Why |
| --- | --- |
| **A must with a time of day, due day by day, not done when it ends, is marked not done and costs its reward**, below zero if need be | The malus, using Loop's own ✗ as the third state |
| Weekly, monthly and bonus habits are **never missed this way** | Their day isn't fixed, or missing them is allowed |
| **A miss ticked later is done in time**: the minutes come back and it earns its reward; **skipped** gives the minutes back too. No "done late" any more (2026-12-07) | "Always assume done in time, but forgot to tick" |
| **Owed minutes carry over** the day start, and **the gate pays them back first** | A debt that vanished overnight, or an unlock the bank can't pay for, would make it toothless (the gate used to say "unlock" and fail silently) |
| Only today and yesterday are settled, and **nothing before the first look** | No charging years of Loop history on install |
| A miss is told in **one notification**, in place of the nudge, outside the day's cap, silent in quiet hours | It's news about the bank, not a nudge |
| Unticking on Today or a widget **clears** the day instead of marking it not done | Not done now means missed |
| The Habits tab's tap cycles **done → skipped → not done**, three steps; Loop's no counts as not done | Skipping is the way to excuse a day; a separate no added a fourth tap for nothing |
| The Brain **counts from a start day** that puts it at **level 10** when first worked out, never before 2026 | Level 37 from years of Loop history said nothing |
| **Battery**: the blocking service drops its usage-check timer as soon as a non-limited app is in front | It used to wake every 10 s until the next check, up to an hour after leaving a limited app |
| Kept: the slipping nudges, the combos and the report | Each still earns its place; the misses lean on the same reminders and report rather than adding screens |

## Blocking stopped

Asked on 2026-12-07: "To avoid the app shutting down or being shutdown, send me a notification when
it's detected (or when I open the app, up to 2 times per day in the morning and afternoon)".

| Decision | Why |
| --- | --- |
| A notification when the blocking service is **off, or on but not running**, with an Open Accessibility button | The two ways no gate can open; the dashboard already told, but only once the app was opened |
| It looks when the app is opened, at **09:00 and 15:00**, with the reminders' alarm, and **two minutes after** the service lets go or the phone or app restarts | Soon after it happens, without a timer of its own beyond two alarms a day |
| **Once in the morning, once in the afternoon** at most, never in the quiet hours, reminders on or not | "Up to 2 times per day in the morning and afternoon" |
| A boot receiver | After a restart, Xiaomi often leaves the service stopped, and the alarms are gone until the app runs |

## Cleanup

Picked on 2026-12-07 from a list of every feature, each kept, simplified or removed: "The app is
getting a bit heavy now".

| Decision | Why |
| --- | --- |
| **About** checks that the app runs: the blocking service, usage access, display over apps, notifications, battery, Xiaomi pop-ups; then the version and the credit to msbelaid's PlugBrain. No source-code or bug links | "Keep reference to msbelaid as credit. But this is a personal app so remove unnecessary stuff, add info like if the app is running correctly" |
| A habit's page: a **small strength line**, the weekday it slips on as **one line** under the calendar, and **two rows** of numbers | Simplified; the calendar already shows the last 30 days |
| The Brain report: **two tiles and four rows** (musts kept, strength; perfect days, minutes earned, time in the blocked apps, gates walked away from), then stronger and weaker with **one number each**. No XP, full rows, screen time or minutes spent | "Too many numbers" |
| The Reminders sheet lists no muted habits: a mute from a reminder ends on its own after a week | Simplified, with the fixed quiet hours |

## Boss fights

Asked after some weeks of use: "the levels are having no impact. Very arbitrary … the boss health (e.g a boss
per week, or a target you choose the boss each week or you may challenge a big one. Maybe a reward
system (cheat meal...)". The picks came from a list of options; the rules were then agreed in four
stages, all four in: the engine, the fight on screen, the stakes and the shop, and the raid,
trophies and records.

| Decision | Why |
| --- | --- |
| **A boss with a length**: 3, 5, 7 or 10 days, or to Saturday, picked from three a day at Minion, Champion and Titan | "Let's make the bosses have an amount of days, not always 7 … choose the boss with its days variant depending on my kind of month/week" |
| **Health from the last 28 days**: average daily damage × days × 80/100/125% | A fair fight for the player as they are now, harder or easier by choice |
| **XP is damage**; a cleared row is a critical, a perfect day the ultimate; **a must missed heals** the boss, unless a shield took it | "XP becomes damage", "Misses heal the boss", with the shields still worth something |
| **A random weak tag** doubles that tag's hits | "Let's make the tags randomly chosen" |
| **No fight on, no free minutes**: every blocked app has 0 minutes, and nothing is overdue, until a boss is picked | "Let's make all the tracked apps 0 time until you pick a boss. So the boss starts the 'session'" |
| **Level = bosses beaten**, from 0, a Titan counts 2; **three losses in a row** take one away; the **rank** (Rank and file, Enforcer, Anguis) follows the level and sets the bosses drafted | "Level = bosses beaten … marry this with the rank idea … analyze possibility of losing levels after many losses", "Yes start at 0" |
| **Coins**: a prize a day by difficulty; an escape leaves a **debt** as far as you fell short; a **rematch** pays half as much again and refunds the old debt | "Coin debt, as far as you fell short", "The boss comes back" |
| **Bosses from Trails**, the arcs played only (Sky, Crossbell, Cold Steel); **pictures from the gallery, on the phone only** | "Let's take names from Trails (Falcom) series bosses"; their art can't go in a public repository |
| The Brain level and its start day are **gone**; XP stays as damage | Replaced: "the levels are having no impact" |
| **Victory buff** +5 min on every app (+10 after a Titan), **curse** −5, for 7 days; the newest replaces the last | "Victory buff", "The boss's curse"; never stacking keeps limits readable |
| **A wager** in the draft: the app named is **closed the whole next day** on a loss, no habit or bank opening it | "Your own wager"; a stake that can't be bought off |
| **The shop**, closed while coins or the bank owe; treats **on honor**, passes the app applies: shield 120, skip pass 150, free night 19:00–23:00 200, double bank day 250 | "Shop closed while the bank owes", "A reward shop — Suggest a first list", "Rewards the app gives — … passes, like a free night or a shield" |
| The first menu: coffee out 80, sweet treat 120, movie night 250, gaming evening 300, cheat meal 400, new book 500, day trip 1,200, new game 1,500; **editable** | Suggested in the rules page, "all of it editable" |
| A free night's minutes **don't count** against the limit afterwards, and aren't charged as overdue | Otherwise the gate would come back at 23:00 owing the whole night |
| A double bank day doubles **rewards only**; a miss still costs its own | "Habit rewards count twice tomorrow" |
| **A monthly raid**, from the top tier open, all month alongside the fights; 300 coins and two levels when won, nothing when lost | "A monthly raid" |
| The first raid starts the day it's made, with **the days left** in the month | Started mid-month, a whole month's health couldn't be beaten |
| **A trophy wall** of every boss and raid beaten | "Trophy wall" |
| **Records in place of the Brain report**: twelve badges with bronze, silver and gold, then the week or month, **ahead or behind** the one before | "the statistics screen would become a game achievements but still reflects the same idea (streaks, falling short or doing better)" |
| Records count **from the game's first fight** | Years of Loop history would hand out gold at once, as the Brain level did |
| No loot chest | A maybe; left for later |

## Two tabs for the day, no free skips, the quick shop

Asked after stage 4: "Let's avoid tapping to skip and free skips", "The first screen is now a bit
too cluttered, let's move today's habits cards to a new tab … The habits tab is very redundant",
"we can add a sort of quick shop feature if an important habit is missed".

| Decision | Why |
| --- | --- |
| **No free skips**: a tap marks done or not done; a day is skipped only with a skip pass | The 150-coin pass meant nothing while a tap skipped for free |
| **Today is the game**: the boss, the raid, level, coins and stakes with Shop, Trophies and Records, the stats, then the status and the time bank | "its own interface with the boss, stats and similar info reorganized" |
| **Habits is the day's tiles**; the Loop-style list becomes **Past days**, behind a clock button, with New habit and Import | The old tab was only for earlier days and editing, which the tiles' pages and this button cover |
| **The quick shop**: a missed must gets a card with a skip pass and a shield, buyable while the bank's only debt is that miss's; the miss's notification has the skip pass | A miss usually puts the bank below zero, which would close the shop just when it's needed |

## Harsher misses, debt that cuts limits, the Thursday review, Ramadan

Asked once the quick shop was in: "we may need to make the penalties harsher as I don't feel them
right now". Of the harsher penalties offered, "Go with every must missed costs minutes and debt
shrinks limits". Of the Level Two ideas not picked before: "let's do the Sunday habits review, but
do them Thursday evening", and "seasonal event for Ramadan".

| Decision | Why |
| --- | --- |
| **Every must missed costs its reward**: one without a time of day as its day ends, one due a few times a week or month as its period ends, for each time short | "Every must missed costs minutes"; only timed musts cost before, so most misses were free |
| A day skipped in a week or month counts as a time done | A skip pass bought for it has to save something |
| Loop's rolling frequencies (every other day) aren't charged | Their days roll on, with no end to settle on |
| Yesterday's misses together in **one notification** at the day start, and a quick-shop card each, with the skip pass only | A pile of notifications at 04:00 helps nobody; a shield bought today guards from today on |
| **A day that starts owing cuts every limit by the debt, all day**, even once it's paid back | "Debt shrinks limits"; the debt carried in is the stake, so paying it back in the morning doesn't undo it |
| The cut floors a limit at 0 and adds to the buff or the curse | One limit for the gate, the service and the Limits tab |
| Yesterday's misses, settled as the day starts, count in what it **started owing** | Missed as their day ended, they're the debt the day carries, not the next day's |
| **The review on Thursday at 20:00**, of the seven days from Friday | "do them Thursday evening": the weekend starts with the week read |
| Its rescue suggests one change, **made only on a tap**; never a shorter dhikr | "Suggestions that change a habit always ask first"; 33 or 100 is the dhikr itself |
| **Ramadan from the Umm al-Qura calendar**, movable a day either way | Java has it, no network; where the moon is sighted locally the start can differ by a day |
| Seasons for its **days, nights and last ten nights**, nights from the eve | Tarawih starts the night before the 1st; Laylat al-Qadr's odd nights start on the eve of the 21st |
| Out of season a habit is **hidden, not due, its score frozen** | "Seasonal habits need to be switched on and off cleanly, without hurting streaks" |
| **Ramadan's habits in one tap**, and **coins count twice** all month | The seasonal event's own habits and double rewards; double coins, not minutes, as Ramadan is for less phone |

## Days away and the comeback week

Asked: "There are cases like holidays or travel where some habits become hard to do, so we should
still keep the penalties for the musts, and still lose time, but not break streaks (give a chance
when coming back to resume the pace, with encouragement as usually we lose the steam after a
travel)", and "Make it possible to be retroactive in case I didn't set it on time".

| Decision | Why |
| --- | --- |
| **Misses away cost** their minutes, are marked ✗ and heal the boss | "keep the penalties for the musts, and still lose time" |
| **Days away wait**: no streak broken, strength frozen, not counted absent for health, perfect days in a row kept | "but not break streaks"; strength and health falling through a trip would say the same thing the streak no longer says |
| Set **up to two weeks back**, ahead with no limit but a year, **two months long** at most | "retroactive in case I didn't set it on time"; further back would rewrite history, longer would be a pause, not a trip |
| **A comeback week**: one missed day of each habit spared | "give a chance when coming back to resume the pace": the first days back are the hardest |
| Its goal: **three days at the pace kept before leaving** | "resume the pace": your own pace, not a perfect day |
| A **welcome back** notification, the comeback card, a toast when back on pace | "with encouragement as usually we lose the steam after a travel" |
| Stretches are saved **in the tracker's file**, with the habits | Streaks, strength and the export read them from the same place as the check marks |

## Screens

- **Today is the first tab**: Ramadan's card while it's on, the Thursday review until it's read,
  the boss card (a tap opens the fight page), the raid, the player's card with Shop, Trophies and
  Records, the stats (a tap opens the records), Ramadan's card the month before, the habits that
  need you, then the status and time bank cards. The status card jumps to the top when blocking
  needs attention.
- **Habits** tab: today's habits as tiles in rows by tag (tap ticks, hold opens the habit's page,
  with Edit), the ones that need you first, and the quick shop for a must missed today or yesterday. Five tiles a
  row, three with a large font. A clock opens **Past days**, the Loop-style list (last 4 days)
  with New habit and Import.
- **Limits** tab: the two cards, daily limits, and setup (blocked apps, day start, reminders,
  your data).
- **Widgets**: a 1×1 habit tile (tap ticks or clears today, a dot for its health, a ✗ once missed), a 2×2 habit
  health (today's musts and bonuses done, the habits that need you, the boss's health left) and a 2×1 time bank,
  plain RemoteViews.

## Open questions

- **Unblocking an app frees it at once**, which gets around the next-day lock. Make removing an app
  from the blocked list wait for tomorrow too? The catch: an app removed by mistake stays blocked
  until then. Not answered yet.
- **`master` or `main`.** The default branch is `master`; renaming it is a GitHub setting.

## Repository

- `master` is the default branch and holds everything. Work happens on
  `project/habit-enforcer-exploration-2fztwi` and `master` fast-forwards to it when asked.
