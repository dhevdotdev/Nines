package dev.dhev.nines.data.backup

import androidx.room.useWriterConnection
import androidx.room.withTransaction
import dev.dhev.nines.data.local.EntryDao
import dev.dhev.nines.data.local.HabitDao
import dev.dhev.nines.data.local.NinesDatabase
import dev.dhev.nines.data.local.ScheduleVersionDao
import dev.dhev.nines.data.local.entity.EntryEntity
import dev.dhev.nines.data.local.entity.HabitEntity
import dev.dhev.nines.data.local.entity.ScheduleVersionEntity
import java.time.Clock

data class ImportSummary(
    val habitsAdded: Int,
    val entriesAdded: Int,
    val habitsUntouched: Int,
)

/**
 * Exports every Habit (archived ones included) with its Schedule history and Entries, and merges
 * an export back in. Import only adds: a Habit is matched by uuid, an existing Habit is never
 * edited, and an Entry or Schedule version already present for the same day is left as it is, so
 * importing the same file twice changes nothing the second time. [restore] is for the habits file.
 */
class BackupRepository(
    private val database: NinesDatabase,
    private val habitDao: HabitDao,
    private val scheduleVersionDao: ScheduleVersionDao,
    private val entryDao: EntryDao,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    suspend fun export(): BackupFile = database.withTransaction {
        BackupFile(
            exportedAt = clock.instant(),
            habits = habitDao.getAll().map { habit ->
                BackupHabit(
                    uuid = habit.uuid,
                    name = habit.name,
                    type = habit.type,
                    unit = habit.unit,
                    color = habit.color,
                    iconKey = habit.iconKey,
                    backgroundStyleKey = habit.backgroundStyleKey,
                    archivedAt = habit.archivedAt,
                    createdAt = habit.createdAt,
                    schedule = scheduleVersionDao.getVersions(habit.id).map {
                        BackupSchedule(it.effectiveFromDate, it.targetNumerator, it.targetDenominator, it.targetValue, it.targetKind)
                    },
                    entries = entryDao.getEntries(habit.id).map {
                        BackupEntry(it.date, it.state, it.numericValue, it.notes, it.tzOffsetMinutes, it.createdAt, it.updatedAt)
                    },
                )
            },
        )
    }

    /**
     * Makes everything committed so far survive a power cut, which a commit alone does not
     * (https://sqlite.org/pragma.html#pragma_synchronous). Never waits: returns false if a reader or
     * writer kept SQLite from moving its whole log into the database file.
     */
    suspend fun reachDisk(): Boolean = database.useWriterConnection { connection ->
        connection.usePrepared("PRAGMA wal_checkpoint(PASSIVE)") { result ->
            result.step()
            val wasBlocked = result.getLong(0) != 0L
            val pagesInLog = result.getLong(1)
            val pagesMoved = result.getLong(2)
            !wasBlocked && pagesInLog == pagesMoved
        }
    }

    suspend fun import(file: BackupFile): ImportSummary = database.withTransaction {
        var habitsAdded = 0
        var entriesAdded = 0
        var untouched = 0
        for (incoming in file.habits) {
            val existing = habitDao.getByUuid(incoming.uuid)
            val habitId = existing?.id ?: insertHabit(incoming).also { habitsAdded++ }
            if (existing != null) untouched++
            mergeSchedule(habitId, incoming)
            entriesAdded += mergeEntries(habitId, incoming)
        }
        ImportSummary(habitsAdded, entriesAdded, untouched)
    }

    /**
     * Brings back Habits from a habits file, which can be newer than this phone. Unlike [import], a
     * Habit already here takes the file's details and Schedule, and each day keeps the later Entry.
     */
    suspend fun restore(habits: List<BackupHabit>) = database.withTransaction {
        for (incoming in habits) {
            val existing = habitDao.getByUuid(incoming.uuid)
            if (existing != null) {
                habitDao.update(incoming.toEntity(existing.position).copy(id = existing.id))
                scheduleVersionDao.deleteVersions(existing.id)
            }
            val habitId = existing?.id ?: insertHabit(incoming)
            mergeSchedule(habitId, incoming)
            val known = entryDao.getEntries(habitId).associateBy { it.date }
            addEntries(habitId, incoming.entries.filter { entry -> known[entry.date]?.updatedAt?.isBefore(entry.updatedAt) ?: true })
        }
    }

    private suspend fun insertHabit(incoming: BackupHabit): Long = habitDao.insert(incoming.toEntity(position = habitDao.nextPosition()))

    private suspend fun mergeSchedule(habitId: Long, incoming: BackupHabit) {
        val known = scheduleVersionDao.getVersions(habitId).map { it.effectiveFromDate }.toSet()
        incoming.schedule.filter { it.effectiveFrom !in known }.forEach {
            scheduleVersionDao.insert(
                ScheduleVersionEntity(
                    habitId = habitId,
                    effectiveFromDate = it.effectiveFrom,
                    targetNumerator = it.targetNumerator,
                    targetDenominator = it.targetDenominator,
                    targetValue = it.targetValue,
                    targetKind = it.targetKind,
                ),
            )
        }
    }

    private suspend fun mergeEntries(habitId: Long, incoming: BackupHabit): Int {
        val known = entryDao.getEntries(habitId).map { it.date }.toSet()
        val fresh = incoming.entries.filter { it.date !in known }
        addEntries(habitId, fresh)
        return fresh.size
    }

    private suspend fun addEntries(habitId: Long, entries: List<BackupEntry>) = entries.forEach {
        entryDao.upsert(
            EntryEntity(
                habitId = habitId,
                date = it.date,
                state = it.state,
                numericValue = it.numericValue,
                notes = it.notes,
                tzOffsetMinutes = it.tzOffsetMinutes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt,
            ),
        )
    }
}

private fun BackupHabit.toEntity(position: Int) = HabitEntity(
    uuid = uuid,
    name = name,
    type = type,
    unit = unit,
    color = color,
    iconKey = iconKey,
    backgroundStyleKey = backgroundStyleKey,
    position = position,
    archivedAt = archivedAt,
    createdAt = createdAt,
)
