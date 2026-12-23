# Keep a habits file

Nines saves every Habit to a file the user picks, and a new install restores from it. The format is in `docs/habits-file.md`.

## How to get to it (user POV)

Settings, then `Sync` under "Your data".

## What to drive

Android's file picker needs a phone or an emulator. On an emulator, pick the device's own `Documents` folder, so `adb shell cat /sdcard/Documents/nines-habits.json` can read the file.

1. Tap `Create a habits file` and save. The row shows the file's name and `Saved just now`.
2. Mark a Habit done. Two seconds later the file has the Entry, and `savedAt` moved.
3. Leave the app and run the background job with `adb shell cmd jobscheduler run -f dev.dhev.nines 1900000000`.
4. Change a Habit's name in the file, then return to the app. Nines puts the name back and shows `The file had changed`.
5. Delete the file, then return to the app. The row says `Can't find nines-habits.json`, and the Habits are still there.
6. Reinstall, then tap `Use a habits file you have`. Nines offers to restore, and says when the file was saved.
7. Rename a Habit, tap `Stop saving`, then pick the file again. Nines asks, because the names differ. `Add to this phone` brings the old name back.

Proof: compare the file with `select * from entries;` and the streaks on the home list.

## Gotchas

- Edit the file in place. Moving or replacing it with `adb` in `Download` leaves that folder's index out of step and crashes Android's media process.
- Nines leaves an unreadable file alone for a minute. Return to the app once to start the minute, and again after it to see the repair.
