package dev.dhev.nines.data.backup

import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind
import java.time.Instant
import java.time.LocalDate

/** The portable, human-readable shape of a Nines export. Scores and streaks are derived, never stored. */
data class BackupFile(
    val exportedAt: Instant,
    val habits: List<BackupHabit>,
) {
    companion object {
        const val FORMAT = "nines-export"
        const val VERSION = 1
    }
}

data class BackupHabit(
    val uuid: String,
    val name: String,
    val type: HabitType,
    val unit: String?,
    val color: Int,
    val iconKey: String,
    val backgroundStyleKey: String?,
    val archivedAt: Instant?,
    val createdAt: Instant,
    val schedule: List<BackupSchedule>,
    val entries: List<BackupEntry>,
)

data class BackupSchedule(
    val effectiveFrom: LocalDate,
    val targetNumerator: Int,
    val targetDenominator: Int,
    val targetValue: Double?,
    val targetKind: TargetKind?,
)

data class BackupEntry(
    val date: LocalDate,
    val state: EntryState,
    val numericValue: Double?,
    val notes: String?,
    val tzOffsetMinutes: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
)

class BackupFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)
