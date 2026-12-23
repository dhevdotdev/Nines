package dev.dhev.nines.data.sync

import androidx.room.withTransaction
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.local.NinesDatabase
import dev.dhev.nines.data.local.entity.ChangeAction
import dev.dhev.nines.data.local.entity.ChangeEntity
import dev.dhev.nines.data.local.entity.HabitEntity
import dev.dhev.nines.data.local.entity.SkipReason
import dev.dhev.nines.reminders.HabitReminders
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant

/** Applies changes to the Habits. A change and the record of its id are saved together, so each applies once. */
class ChangeApplier(
    private val database: NinesDatabase,
    private val habits: HabitRepository,
    private val reminders: HabitReminders,
    private val clock: Clock,
) {
    private val changes = database.changeDao()
    private val habitChanges = HabitChanges(database, habits, clock)

    /** Notes which handled changes the file still lists, and returns the ones not handled yet. */
    suspend fun unhandled(listed: List<Change>): List<Change> = database.withTransaction {
        val ids = listed.map { it.id }.toSet()
        val handled = changes.ids().toSet()
        val marked = changes.idsInFile().toSet()
        (marked - ids).forEach { changes.setInFile(it, false) }
        (ids intersect (handled - marked)).forEach { changes.setInFile(it, true) }
        listed.filter { it.id !in handled }
    }

    /**
     * Declines the clears in [ids], including those missing from [listed]. All at once, so a restart
     * can't leave some of them to be applied later.
     */
    suspend fun decline(ids: Set<String>, listed: List<Change>) = database.withTransaction {
        val open = ids - changes.ids().toSet()
        val (known, missing) = open.partition { id -> listed.any { it.id == id } }
        listed.filter { it.id in known }.forEach { record(it, habitOf(it), Outcome.Skipped(SkipReason.DECLINED)) }
        changes.insertMissing(missing.map { ChangeEntity(it, now(), SkipReason.DECLINED, action = ChangeAction.CLEAR_ENTRY, inFile = false) })
    }

    suspend fun apply(change: Change) = withContext(NonCancellable) {
        val changed = database.withTransaction {
            if (changes.has(change.id)) return@withTransaction null
            val outcome = habitChanges.carryOut(change, habitOf(change))
            val habit = habitOf(change)
            record(change, habit, outcome)
            habit.takeIf { outcome == Outcome.Applied }
        }
        if (changed != null) updateReminder(changed.id, change.request)
    }

    private suspend fun habitOf(change: Change): HabitEntity? = change.habit?.let { database.habitDao().getByUuid(it) }

    private suspend fun record(change: Change, habit: HabitEntity?, outcome: Outcome) {
        val request = change.request
        val entry = (request as? ChangeRequest.SetEntry)?.to
        val skipped = outcome as? Outcome.Skipped
        changes.insert(
            ChangeEntity(
                id = change.id,
                handledAt = now(),
                skipReason = skipped?.reason,
                detail = skipped?.detail,
                found = skipped?.found,
                action = change.action,
                habitName = (request as? ChangeRequest.AddHabit)?.name ?: habit?.name,
                date = request.date,
                state = entry?.state,
                numericValue = entry?.numericValue,
                unit = habit?.unit,
                editedFields = (request as? ChangeRequest.EditHabit)?.fieldNames?.joinToString(", "),
                inFile = true,
            ),
        )
    }

    private fun now(): Instant = Instant.ofEpochMilli(clock.millis())

    private suspend fun updateReminder(habitId: Long, request: ChangeRequest) = when (request) {
        ChangeRequest.ArchiveHabit -> reminders.onArchived(habitId)
        ChangeRequest.RestoreHabit -> reminders.onRestored(habitId)
        else -> reminders.onEdited(habitId)
    }
}
