# Archiving replaces deletion for habits

`HabitRepository.archiveHabit` has never been a hard delete — it sets `archivedAt` on the entity and leaves all history intact. `restoreHabit` clears `archivedAt` and re-appends the habit to the end of the active list; there's a dedicated Settings → Archived Habits screen for this. UI icons/labels for this action say "Archive," but the underlying action type is still named `HabitsAction.DeleteHabit` — a rename to match, not a behavior change.

**Why**: a habit's entry history has real value even after the user stops tracking it (streaks, scoring, past data) — a real delete would throw that away irrecoverably on a single accidental swipe, which is an unacceptably easy way to lose data on a gesture-driven list.

**Consequences**: swiping, and every action on the active list, only archives. Permanent deletion is a separate, confirmed action that exists only on the Archived Habits screen (`HabitRepository.deleteArchivedHabit`), and the query refuses a habit that is not archived. Don't repurpose the archive swipe for it.
