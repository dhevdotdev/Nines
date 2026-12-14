---
name: verify-nines
description: Launch, drive and prove behaviour in Nines, the Android habit tracker, on an attached phone or in apksim. Use to see a change working in the real UI, to reproduce a bug, or before saying a change works.
---

# Verify Nines

Nines is a single-activity Compose app (`dev.dhev.nines/.MainActivity`). Verification runs the debug APK on an attached phone, or in apksim when there is none, and reads state from the screen and from the Room database.

apksim is Google's experimental runtime in the Android CLI (1.1.17205650 or later, Apple silicon or Linux x86_64). It runs one app as a desktop process on Android 17, behind `ANDROID_CLI_APKSIM=1`, which the scripts set. Use it or a phone; no emulator is needed.

## Doctor

Run `.agents/skills/verify-nines/scripts/doctor.sh`. Every line must say `ok`. A GraalVM `java` fails the Android build, so put a full JDK 25 first (the repo pins daemon JVM 25; Amazon Corretto 25 works). Without an SDK, set `ANDROID_HOME` or `sdk.dir` in `local.properties`.

## Launch

`.agents/skills/verify-nines/scripts/launch.sh` builds the debug APK, installs it and starts it. It prints `ready on <target>`, and every other script then drives that target only.

| Target | When | Data |
| --- | --- | --- |
| Phone | one is attached | Kept. An existing Nines is first backed up to `~/.nines-verify/`. |
| apksim | no phone, or `launch.sh --apksim` | Wiped, so onboarding ("Build a reliable routine", "Page 1 of 4") is on screen. |

Pick the target by what the change needs:

- **`--apksim`**: onboarding, seeded history, and anything that creates or edits habits.
- **Phone**: haptics, the soft keyboard, system bars, how motion feels, and whether a reminder arrives while the phone is idle or saving battery.

apksim runs the real Android 17 framework over simulated system services. Reminders do fire there and `android apksim -- dumpsys --instance nines-verify notification` (with `ANDROID_CLI_APKSIM=1`) lists what they post, which proves Nines' own reminder logic. It grants every permission unless started with `--deny-permissions`, and says nothing about older Android versions or a phone's speed.

A phone can hold real habits. Add your own habit, act only on that one, and delete it when you finish. If `launch.sh` refuses to install, use `--apksim`; uninstalling Nines would delete its habits.

## Drive

`scripts/ui.py` is the harness:

- `ui.py dump` lists visible nodes with text, content description and bounds.
- `ui.py tap "<text or content-desc>"` taps a node's centre.
- `ui.py type "<text>"` types into the focused field.
- `ui.py back` presses Back, and `ui.py swipe X1 Y1 X2 Y2 [MS]` drags.
- `ui.py shot <file.png>` saves a screenshot.

Use content descriptions, which are stable: `Add habit`, `Mark <name> complete`, `Mark <name> incomplete`, `Settings`, `Reorder habits`, `Choose a date`, and the day rail's `Tuesday, November 10` style labels. Wait about two seconds after a tap before dumping, because sheets animate. `ui.py swipe 540 1900 540 500 300` scrolls a sheet.

On a phone the soft keyboard covers the lower half of a sheet, so send `ui.py back` before scrolling, and type one word at a time because autocomplete appends suggestions. apksim has no soft keyboard: there `ui.py back` closes the sheet.

apksim's clock is UTC. Before 05:30 in India it shows yesterday as today.

- `scripts/seed.py` replaces the habits in apksim with six habits and 60 days of history (boolean, measurable, weekly targets, streaks), for screenshots and for driving past dates or numeric editing. Run it after `launch.sh --apksim`, then tap `Skip` if onboarding is still open.

`features/README.md` lists what to drive and what proves each feature.

## Evidence

Write to a scratch folder outside the repository.

- Screenshots: `ui.py shot <scratch>/name.png`, taken before and after the action.
- State: `scripts/db.sh "select * from entries;"` reads the Room database. A claim about an Entry needs its row (`state`, `date`, `numericValue`), not only what the card says. `date` is days since the epoch.
- `scripts/instrumented.sh` runs the instrumented tests in apksim, or one class when given its full name. They cover Room, migrations, reminder notifications and Compose semantics on Android 17 only; CI repeats them, except the reminder ones, on an Android 14 emulator.
- `./gradlew :app:testDebugUnitTest` is the regression pin for scoring and presentation logic. It does not prove anything a user sees.
- A run that could not complete is inconclusive, not a pass. Say which target you used.

## Cleanup

`scripts/cleanup.sh` ends the simulator. On a phone it only returns to the home screen: a force-stop would cancel the reminders until Nines is next opened. Evidence stays in your scratch folder.
