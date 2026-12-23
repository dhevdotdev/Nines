# The habits file

With sync on, Nines keeps one JSON file up to date with every Habit. You choose where it lives in Settings, under Sync. Read it from any script or app.

**Don't edit it.** Nines replaces the whole file each time it saves, so an edit is lost. To log or edit Habits from outside, use a [changes file](changes-file.md).

## When it changes

Nines saves shortly after a Habit, Entry or Schedule changes, when you open the app, and about once an hour in the background. Android can delay background work. If nothing changed, Nines leaves the file alone. The Score moves with the date, so expect at least one save a day.

The app that stores the file uploads it, so a copy elsewhere can be older. Check `savedAt`.

## Example

```json
{
  "format": "nines-habits",
  "version": 1,
  "about": "Nines replaces this file each time it saves, so changes made here are lost.",
  "writer": "3f0d5c1e-8a52-4c0e-9d57-2b8f6f0f6a11",
  "savedAt": "2026-03-14T18:30:05.120Z",
  "timeZone": "Europe/Lisbon",
  "scoresFor": "2026-03-14",
  "habits": [
    {
      "uuid": "b7a1c9de-52f4-4f0b-8f0a-6d1f7a3c2e90",
      "name": "Read",
      "type": "NUMERICAL",
      "unit": "pages",
      "color": -291840,
      "iconKey": "book",
      "backgroundStyleKey": null,
      "archivedAt": null,
      "createdAt": "2026-03-13T07:00:00Z",
      "schedule": [
        {
          "effectiveFrom": "2026-03-13",
          "targetNumerator": 1,
          "targetDenominator": 1,
          "targetValue": 20,
          "targetKind": "AT_LEAST"
        }
      ],
      "entries": [
        {
          "date": "2026-03-14",
          "state": "IN_PROGRESS",
          "numericValue": 12,
          "notes": null,
          "tzOffsetMinutes": 0,
          "createdAt": "2026-03-14T18:30:02.004Z",
          "updatedAt": "2026-03-14T18:30:02.004Z"
        }
      ],
      "score": 0,
      "streak": 0,
      "streakUnit": "DAYS"
    }
  ]
}
```

## Top level

| Field | Meaning |
| --- | --- |
| `format` | Always `nines-habits`. |
| `version` | `1`. A higher number means the format changed in a way older readers can't handle. |
| `about` | A note for people who open the file. |
| `writer` | The phone that saves the file. It changes each time a phone starts using it. |
| `savedAt` | When Nines saved the file, in UTC. |
| `timeZone` | The phone's time zone. Use it to work out which day it is for the phone, because `scoresFor` is only the day of the last save. |
| `scoresFor` | The date every `score` and `streak` was worked out for. |
| `habits` | Every Habit, archived ones included, in list order. |
| `changes` | What became of the changes in a [changes file](changes-file.md#results). Only there once Nines has read one. |

New fields can appear without a new version, so ignore the ones you don't know.

## Habit

| Field | Meaning |
| --- | --- |
| `uuid` | Stays the same for the life of the Habit. |
| `type` | `BOOLEAN` (done or not) or `NUMERICAL` (a value against a target). |
| `unit` | What a value counts, such as `pages`, or null. |
| `color` | The Habit's color as a signed 32-bit ARGB number. |
| `archivedAt` | When the Habit was archived, or null if it is active. |
| `schedule` | Every Schedule the Habit has had. Each applies from `effectiveFrom` until the next one. |
| `entries` | One per day that has something recorded. A missed day has no Entry. |
| `score` | From 0 to 1, or null for an archived Habit. |
| `streak`, `streakUnit` | The current Streak in `DAYS` or `WEEKS`, or null for an archived Habit. |

`targetNumerator` and `targetDenominator` say how often: `3` and `7` mean three times a week. `targetValue` and `targetKind` (`AT_LEAST` or `AT_MOST`) are set for numerical Habits.

An Entry's `state` is `COMPLETED`, `SKIPPED`, or `IN_PROGRESS` for a value that doesn't meet the target. `date` is the day it counts for, as the phone saw it.

## Restoring

Pick the file in Settings, under Sync, on a new phone or after reinstalling. Nines asks first and says when the file was saved, because a storage app can hand over an older copy.

If the phone has none of the file's Habits, Nines adds them. If it has some of them and they differ, you choose:

- **Add to this phone** adds what the phone lacks. For a Habit that both have, the file's details and Schedule replace the phone's, and each day keeps the Entry with the later `updatedAt`.
- **Replace the file** leaves the phone as it is and saves over the file.

That phone then takes over the file, and the old one stops saving.

Reminders aren't in the file, so set them again.
