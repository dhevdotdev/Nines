package dev.dhev.nines.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate

/** What a change asks for. [key] is its name in the changes file. */
enum class ChangeAction(val key: String) {
    SET_ENTRY("setEntry"),
    CLEAR_ENTRY("clearEntry"),
    ADD_HABIT("addHabit"),
    EDIT_HABIT("editHabit"),
    ARCHIVE_HABIT("archiveHabit"),
    RESTORE_HABIT("restoreHabit"),
}

/** Why Nines did not apply a change. The names are part of the habits file's format. */
enum class SkipReason {
    INVALID,
    UNKNOWN_HABIT,
    HABIT_EXISTS,
    HABIT_ARCHIVED,
    WRONG_KIND,
    DATE_OUT_OF_RANGE,
    DIFFERENT_VALUE,
    DECLINED,
}

/**
 * One change from the changes file that Nines has applied or skipped. Rows are kept for good, so a
 * change never applies twice. A row restored from a habits file has only its id and result.
 */
@Entity(tableName = "changes")
data class ChangeEntity(
    @PrimaryKey val id: String,
    val handledAt: Instant,
    /** Null when the change was applied. */
    val skipReason: SkipReason? = null,
    /** What was wrong with an invalid change. */
    val detail: String? = null,
    /** What the phone held instead of the expected value, as JSON. */
    val found: String? = null,
    val action: ChangeAction? = null,
    val habitName: String? = null,
    val date: LocalDate? = null,
    val state: EntryState? = null,
    val numericValue: Double? = null,
    val unit: String? = null,
    val editedFields: String? = null,
    /** Whether the changes file still listed it at the last read. */
    val inFile: Boolean,
)
