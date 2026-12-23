# Accept changes from a file

Nines reads a changes file the user picked, applies what is new and reports the results in the habits file. The format is in `docs/changes-file.md`.

## How to get to it (user POV)

Settings, then `Sync`. The "Accept changes" group appears once there is a habits file (`sync.md`).

## What to drive

Write the file with `adb shell`, in the device's own `Documents` folder. Take each Habit's `uuid` from the habits file.

1. Pick a changes file that logs one Entry. The row says `1 change applied`, and the Entry is on the home list.
2. Tap the row. The list says what was applied and why the rest was skipped.
3. Add a change whose `from` is wrong, then tap `Sync now`. The Entry stays, and the habits file lists the change under `skipped` with what it `found`.
4. Leave the app, add a change, and run the job with `adb shell cmd jobscheduler run -f dev.dhev.nines 1900000000`.
5. Clear more than 10 days. Nothing changes until you answer `Clear 11 days?`. Shorten the list to 5 and sync: the question stays, now for 5 days.
6. Mark a Habit with an open Reminder as done. Its notification goes away.

Proof: `select * from changes;` and `select * from entries;` against the `changes` object in the habits file.

## Gotchas

- A changed file under the same `id` does nothing. Use a new `id` for each try.
