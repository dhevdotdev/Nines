# 0012: Export and import as a JSON file that merges

## Status

Accepted. Closes issue #2.

## Decision

Settings has "Export habits" and "Import habits". Export writes one JSON file (`format: "nines-export"`, `version: 1`) through the system file picker, with every Habit including archived ones, each Habit's Schedule versions and each Entry. Scores, streaks and gaps are not stored, because they are derived (ADR 0002). Dates are ISO-8601 so the file is readable by people and scripts.

Import merges and only adds:

- A Habit is matched by `uuid`. A Habit already on the device is never edited.
- A day that already has an Entry, or a Schedule version with the same effective date, is left as it is.
- Importing the same file twice changes nothing the second time.

Reminders are not exported. A reminder needs this device's notification permission and alarms, so it is set again in the editor.

## Why

Restore on the same device, move to a new device and hand the data to a script or agent are one need: a portable copy. A raw database dump would break on every schema change and cannot be merged. Merge-only import cannot destroy data, which makes an import safe to try.

## Consequences

- Editing a Habit's name on one device and importing an older file does not roll the name back.
- Moving data from another tracker needs a converter that writes this format.
- A newer export version is refused with a clear message rather than half-read.
