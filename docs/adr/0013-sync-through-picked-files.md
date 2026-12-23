# 0013: Sync through files the user picks, each with one writer

## Status

Accepted. Issue #40.

## Decision

Sync goes through files the user picks in Android's file picker, not a storage service's API. Every file has exactly one writing side:

- The **habits file** is written only by Nines, from one phone. It holds everything an export has, plus each active Habit's Score and Streak for readers.
- Edits made outside Nines come in through a separate **changes file**, which Nines only reads. The habits file says what became of each one.

## Why the file picker

- Nines keeps having no internet permission, account or API key. The storage app does the uploading.
- It works with any storage app the picker offers, including local storage.
- Nines can open only the files the user picked.

## Why two files

The file picker has no way to say "save only if nobody else changed this", and a storage app can return an older copy of a file for a while. With one shared file, either side could replace the other's edit without noticing. With one writer per file, an older copy can delay a change but never lose one.

## Consequences

- Nines never merges the habits file. If someone edits it, the next save replaces the edit, and the Sync screen says so.
- The file is never ahead of the phone's disk. Nines makes SQLite write the habits it read to disk before it writes them to the file, and leaves the file for the next save if SQLite can't finish. Otherwise a power cut after a restore could take the history from both.
- Each time a phone starts using the file it writes a new `writer` id. A phone that finds another id stops saving.
- `savedAt` tells an older copy from an edited one: an edit changes the contents under the same `savedAt`.
- A save is never confirmed by reading the file straight back, because the storage app may still be writing its copy. The next check compares it.
- Some storage apps answer the first read of the changes file with an older copy, and fetch the current one because of that read. They may send no notice when it arrives, and a request to refresh may not bring it sooner. So each check reads the file again after 3 seconds, which is normally enough on Wi-Fi, and once more after 10 for slower connections. The 10 is an estimate. These later looks stop when Nines leaves the screen, and a failed one doesn't count towards the two failed reads that make a problem.
- An unreadable file can be a copy still being written, so Nines leaves it alone. If it is still unreadable a minute or more later, it is damaged and Nines replaces it. Text after the end counts as unreadable, because a storage app can leave the tail of a longer copy behind. So do files too large or too deeply nested to read safely.
- A phone that has none of the file's Habits never replaces the file. It has been emptied, even if someone has since added a Habit to it.
- Picking a file never loses what only the file has: if it holds a Habit or Entry the phone lacks, a later Entry, or different details, Nines asks. Habit details have no edit time, so the user's answer decides: adding takes the file's, replacing keeps the phone's. Import (ADR 0012) still only adds.
- Score and Streak stay derived (ADR 0002). Nines ignores them when it reads the file.
- The export format (ADR 0012) does not change.
- Every change has an id. The phone keeps the ids it has handled for good, in the same transaction as the change itself, so an older copy or a crash never applies one twice.
- Every change says what it expects the phone to have. If the phone has something else, the phone wins and the change is skipped.
- Changes need a habits file, because that is the only place to report the results. Nines saves that file before it applies anything new, so a phone that was emptied or replaced finds out first and applies nothing. While that file is unreadable, new changes wait.
- Nines asks the user before one read clears more than 10 Entries, and remembers which ones until the user answers. An older copy that lists fewer of them can't get past the question.
- A tap and a change can meet, so every write that depends on a read shares a transaction with it. The editor saves only the fields the user changed, because a change can arrive while it is open.
- The changes file has no way to delete a Habit (ADR 0001).
- Reminders stay on the phone, as they do for an export.

## Considered and rejected

- **The Google Drive API.** It can refuse an out-of-date save, but needs a Google sign-in, a cloud project and internet access, and serves only Drive.
- **One shared file with merging.** It would need a stored copy of the last agreed state, and could still lose an edit in the gap between reading and saving.
