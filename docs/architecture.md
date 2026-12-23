# Architecture

Nines is a single-module Android app (`:app`) plus a `:benchmark` module that generates the baseline profile. Everything runs on the device; there is no backend. With sync on, Habits also go to a file the user picked, and changes can come in through a second one. The app that stores those files may upload them.

```mermaid
flowchart TD
    UI["ui/ (Compose screens, one ViewModel + UiState per screen)"]
    SC["scoring/ (pure functions: timeline, score, streaks, frequency progress)"]
    REP["data/ (HabitRepository, ReminderRepository, preference stores)"]
    DB[("Room: nines.db")]
    DS[("DataStore preferences")]
    SYNC["data/sync/ (habits file, changes file)"]
    DOC["Files picked by the user, in any storage app"]
    REM["reminders/ (scheduler, alarm and action receivers)"]
    AL["Android AlarmManager and notifications"]

    UI --> REP
    UI --> SC
    REP --> SC
    REP --> DB
    REP --> DS
    UI --> SYNC
    SYNC --> REP
    SYNC --> DOC
    REM --> REP
    REM --> AL
    AL -->|alarm, boot, notification action| REM
```

## Layers

- `scoring/` holds the domain rules and has no Android dependencies. A Score, Streak or Gap is always derived from Entries and the Schedule in force on each date, never stored (see `docs/adr/0002-score-and-streaks-are-derived.md`). This is the part of the codebase with a coverage floor in CI.
- `data/` exposes repositories over Room (`data/local/`, entities `Habit`, `ScheduleVersion`, `Entry`, `Reminder`, `Change`) and DataStore preference stores for appearance, onboarding and reminder settings. The repository emits one date-bounded Habit timeline that the homepage and detail screens both consume.
- `data/sync/` keeps the habits file up to date (`docs/habits-file.md`, `docs/adr/0013-sync-through-picked-files.md`). `HabitsFileSync.save()` is the one way to save and is safe to call at any time: it reads the file, checks it is still this phone's, and writes only if something changed. It runs shortly after a Room table changes. `ChangesFileSync.sync()` reads the changes file (`docs/changes-file.md`), applies what is new and then saves. `ChangesFileChecks` decides when: as the app comes to the front, on **Sync now** and from an hourly `JobScheduler` job, each followed by two later looks for storage apps that deliver an older copy first. `ChangeApplier` saves each change and its id in one transaction, so a change never applies twice. `HabitRepository` does its own reads and writes in one transaction too, so a tap and a change can't overwrite each other.
- `ui/` is Jetpack Compose with Material 3 Expressive. Each screen has a `UiState`, an action type and a ViewModel (`docs/adr/0008-per-screen-uistate-action-pattern.md`). `ui/nav/Routes.kt` defines Navigation 3 routes.
- `reminders/` schedules exact local-time alarms, posts actionable notifications (mark done, not today, snooze) and restores alarms after a reboot.
- `widget/` is the Glance home-screen widget and the quick-log activity it opens. Both read `observeTodayHabitItems`, the home list's own projection. `drawTodayWidgets` pushes the widget directly instead of through Glance's WorkManager job, which some phones delay by many seconds.
- `di/AppModule.kt` wires everything with Koin (`docs/adr/0004-koin-over-hilt.md`).

## Data

The Room schema is exported to `app/schemas/` and checked in, so every schema change shows in review. Upgrades run the real migrations in `data/local/Migrations.kt`.
