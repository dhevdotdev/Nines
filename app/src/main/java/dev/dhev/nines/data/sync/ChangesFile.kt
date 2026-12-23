package dev.dhev.nines.data.sync

import dev.dhev.nines.data.local.entity.ChangeAction
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind
import java.time.LocalDate

/** One request from the changes file. The format is documented in `docs/changes-file.md`. */
data class Change(
    val id: String,
    val action: ChangeAction?,
    val habit: String?,
    val request: ChangeRequest,
)

sealed interface ChangeRequest {
    data class SetEntry(val date: LocalDate, val from: EntryValue?, val to: EntryValue) : ChangeRequest

    data class ClearEntry(val date: LocalDate, val from: EntryValue?) : ChangeRequest

    data class AddHabit(
        val name: String,
        val type: HabitType,
        val unit: String?,
        val color: Int,
        val iconKey: String,
        val backgroundStyleKey: String?,
        val schedule: ScheduleValue,
    ) : ChangeRequest

    data class EditHabit(
        val name: Edit<String>? = null,
        val unit: Edit<String?>? = null,
        val color: Edit<Int>? = null,
        val iconKey: Edit<String>? = null,
        val backgroundStyleKey: Edit<String?>? = null,
        val schedule: Edit<ScheduleValue>? = null,
    ) : ChangeRequest

    data object ArchiveHabit : ChangeRequest

    data object RestoreHabit : ChangeRequest

    data class Invalid(val detail: String) : ChangeRequest
}

/** A day as a change writes it. Nines works out the state of a numerical day from its value. */
data class EntryValue(
    val state: EntryState?,
    val numericValue: Double?,
    val notes: String? = null,
    val hasNotes: Boolean = false,
)

data class ScheduleValue(
    val targetNumerator: Int,
    val targetDenominator: Int,
    val targetValue: Double?,
    val targetKind: TargetKind?,
)

/** [from] is what the writer expects the phone to have. */
data class Edit<T>(val from: T?, val to: T)

/** The icons, backgrounds and defaults a Habit can be given. */
data class HabitLooks(
    val iconKeys: Set<String>,
    val backgroundStyleKeys: Set<String>,
    val defaultIconKey: String,
    val defaultColor: Int,
)

sealed interface ChangesFileContents {
    data class Readable(val changes: List<Change>) : ChangesFileContents

    data object NewerVersion : ChangesFileContents

    data object Unreadable : ChangesFileContents
}
