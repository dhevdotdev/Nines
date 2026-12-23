# The changes file

Nines can log and edit Habits from a JSON file that your script or another app writes. Choose it in Settings, under Sync, after you have a [habits file](habits-file.md).

Each file has one writer. You write the changes file and Nines only reads it. Nines writes the habits file, which also says what became of each change.

Several scripts or apps can share the changes file only if the service that stores it can refuse a save based on an out-of-date copy. Otherwise one can erase another's changes without noticing.

## How to use it

1. Read the habits file.
2. Add changes to the changes file, each with a new `id`.
3. Read the habits file again later. When a change's `id` is in `applied` or `skipped`, remove the change from your file. Leave it while it is in `waiting`, or not listed.

Nines looks for changes when you open it, when you tap **Sync now** and about once an hour in the background. Android can delay background work.

Some storage apps answer with the copy they already have and only then fetch the current one. So Nines reads the file again 3 and 10 seconds later. When you opened Nines or tapped **Sync now**, it does that only while Nines is on screen. A change that arrives later waits for the next check.

## Example

```json
{
  "format": "nines-changes",
  "version": 1,
  "changes": [
    {
      "id": "0b9d1c1e-log-run",
      "action": "setEntry",
      "uuid": "2f6f0a3c-0a35-4f0e-8a43-6a5f5b0f7d11",
      "date": "2026-03-14",
      "to": { "state": "COMPLETED" }
    },
    {
      "id": "0b9d1c1e-more-pages",
      "action": "setEntry",
      "uuid": "b7a1c9de-52f4-4f0b-8f0a-6d1f7a3c2e90",
      "date": "2026-03-14",
      "from": { "state": "IN_PROGRESS", "numericValue": 12 },
      "to": { "numericValue": 25, "notes": "Finished chapter 3" }
    },
    {
      "id": "0b9d1c1e-clear",
      "action": "clearEntry",
      "uuid": "2f6f0a3c-0a35-4f0e-8a43-6a5f5b0f7d11",
      "date": "2026-03-13",
      "from": { "state": "SKIPPED" }
    },
    {
      "id": "0b9d1c1e-add",
      "action": "addHabit",
      "uuid": "5c0f7a52-6a0d-4a3e-9a51-0e6b1d2f3c4b",
      "name": "Stretch",
      "type": "BOOLEAN",
      "iconKey": "spa",
      "schedule": { "targetNumerator": 3, "targetDenominator": 7 }
    },
    {
      "id": "0b9d1c1e-edit",
      "action": "editHabit",
      "uuid": "b7a1c9de-52f4-4f0b-8f0a-6d1f7a3c2e90",
      "fields": {
        "name": { "from": "Read", "to": "Read books" },
        "schedule": {
          "from": { "targetNumerator": 1, "targetDenominator": 1, "targetValue": 20, "targetKind": "AT_LEAST" },
          "to": { "targetNumerator": 1, "targetDenominator": 1, "targetValue": 30, "targetKind": "AT_LEAST" }
        }
      }
    },
    { "id": "0b9d1c1e-archive", "action": "archiveHabit", "uuid": "9e3b7c64-1d1f-4c39-b1f7-3c1a5d2e8f70" },
    { "id": "0b9d1c1e-restore", "action": "restoreHabit", "uuid": "c4d8e2f1-7a6b-4e5d-9c3f-1b2a3d4e5f60" }
  ]
}
```

## Rules for every change

- `id` is any text of up to 64 characters that you have never used before. Nines handles each `id` once. To try again, send a new one.
- `uuid` is the Habit's `uuid` from the habits file.
- Changes apply in the order listed.
- `from` is what you expect the phone to have at that point, after your own earlier changes in the file. If the phone has something else, it keeps its value and skips the change.
- Leaving out `from` means you expect nothing there. A `setEntry` without `from` can fill an empty day but never replace one.
- If the phone already has what you ask for, the change counts as applied. `addHabit` is the exception: it is skipped with `HABIT_EXISTS`.
- A mistake skips only the change it is in.
- Text can be up to 1,000 characters, and the file up to 1 MB.

Fields have the same names and values as in the habits file. Nines ignores fields it doesn't use, so you can copy an Entry or Schedule from there into `from`.

## Actions

### setEntry

Records a day. `date` can't be in the future or before the day the Habit was created, in the phone's `timeZone`.

- For a `BOOLEAN` Habit, `to` has a `state` of `COMPLETED` or `SKIPPED`.
- For a `NUMERICAL` Habit, `to` has a `numericValue`, or a `state` of `SKIPPED`. Nines works out whether the value meets the target.
- `notes` in `to` replaces the day's note, and null removes it. Leave it out to keep the note. In `from`, notes are compared only if you include them.

### clearEntry

Removes what is recorded on a day. If one read brings more than 10 of these, Nines holds every new change in the file and asks the user first. Those clears stay held until the user answers, even if you split them into smaller batches. Removing them from the file withdraws them.

### addHabit

Needs a new lowercase UUID, `name`, `type` and `schedule`. The Habit starts on the day Nines adds it, so earlier days can't be logged.

You can also set `unit`, `color`, `iconKey` and `backgroundStyleKey`. `unit` is for `NUMERICAL` Habits only.

### editHabit

`fields` can have `name`, `unit`, `color`, `iconKey`, `backgroundStyleKey` and `schedule`, each with `from` and `to`. If one of them doesn't match the phone, Nines changes none of them. A new Schedule applies from the day Nines applies the change. The `type` can't change.

### archiveHabit and restoreHabit

These need only the `uuid`. Nothing in this file can delete a Habit.

## Values for a Habit

- `schedule` is one of the choices in the app: `1` and `1` for daily, `1` to `7` times in `7` days, or `1` time in `2` to `30` days. A `NUMERICAL` Habit also needs `targetValue` and `targetKind`, and a `BOOLEAN` one can't have them.
- `color` is a signed 32-bit ARGB number with full opacity.
- `backgroundStyleKey` is null or one of `rings`, `waves`, `dots`, `peaks`, `sparkle`, `arc`, `zigzag`, `spiral`, `stars`, `confetti`, `stripes`, `hexagon`, `leaves`.
- `iconKey` is one of:

<!-- icons -->
`fitness`, `run`, `walk`, `bike`, `pool`, `weight`, `spa`, `meditate`, `sleep`, `night`, `alarm`, `psychology`, `lightbulb`, `food`, `coffee`, `water`, `blender`, `noSmoking`, `book`, `school`, `language`, `code`, `work`, `checklist`, `timer`, `music`, `piano`, `art`, `palette`, `camera`, `heart`, `people`, `call`, `savings`, `money`, `home`, `cleaning`, `yard`, `park`, `nature`, `sun`, `pet`, `games`, `phone`, `trophy`

## Results

Once Nines reads a changes file, the habits file has a `changes` object:

```json
"changes": {
  "fileProblem": null,
  "waiting": [],
  "applied": [
    { "id": "0b9d1c1e-log-run", "at": "2026-03-14T18:30:05.120Z" }
  ],
  "skipped": [
    {
      "id": "0b9d1c1e-more-pages",
      "at": "2026-03-14T18:30:05.131Z",
      "reason": "DIFFERENT_VALUE",
      "found": { "state": "IN_PROGRESS", "numericValue": 18, "notes": null }
    }
  ]
}
```

`applied` and `skipped` list every handled change that was in your file at the last read, and the ones handled in the last 30 days. The phone remembers every `id` for good. A phone restored from the habits file knows only the listed ones, so remove handled changes from your file. If an older one is still there, `from` stops it from replacing or clearing a newer value or a Habit's details. Nothing stops an old `archiveHabit`, `restoreHabit` or `addHabit`, or a `setEntry` that fills an empty day.

`waiting` lists changes held until the user answers, with the reason `ASKING_USER`.

| Skip reason | Meaning |
| --- | --- |
| `INVALID` | A field is missing or wrong. `detail` says which. |
| `UNKNOWN_HABIT` | No Habit has that `uuid`. |
| `HABIT_EXISTS` | `addHabit` used a `uuid` the phone already has. |
| `HABIT_ARCHIVED` | The Habit is archived. Restore it first. |
| `WRONG_KIND` | The values don't fit the Habit's `type`. |
| `DATE_OUT_OF_RANGE` | The date is in the future, or before the Habit was created. |
| `DIFFERENT_VALUE` | The phone doesn't have what `from` says. `found` says what it has, or is null for an empty day. |
| `DECLINED` | The user chose to keep the day. |

`fileProblem` is set when Nines applied nothing from the file, and is null again after a good read:

- `CANNOT_OPEN`: two reads in a row failed to open the file. It may have been moved or deleted, or the app that stores it can't reach it. If it lasts, the user has to choose the file again.
- `NOT_READABLE`: two reads in a row found broken JSON, text after its end, a file over 1 MB, a change without a usable `id`, or the same `id` twice.
- `NEWER_VERSION`: `version` is higher than this Nines knows.
