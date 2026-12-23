package dev.dhev.nines.ui.settings

import dev.dhev.nines.data.local.entity.ChangeAction
import dev.dhev.nines.data.local.entity.ChangeEntity
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.SkipReason
import dev.dhev.nines.ui.habits.formatEditableValue
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal fun ChangeEntity.toItem(now: Instant, today: LocalDate) = ChangeItem(
    id = id,
    title = title(today),
    result = skipReason?.let { "Skipped. ${reasonText(it)}" } ?: "Applied ${timeAgo(handledAt, now)}",
    isSkipped = skipReason != null,
)

private fun ChangeEntity.title(today: LocalDate): String {
    val habit = habitName ?: "a habit"
    val day = date?.let { " on ${dayText(it, today)}" }.orEmpty()
    return when (action) {
        ChangeAction.SET_ENTRY -> entryTitle(habit) + day
        ChangeAction.CLEAR_ENTRY -> "Clear $habit$day"
        ChangeAction.ADD_HABIT -> "Add $habit"
        ChangeAction.EDIT_HABIT -> "Edit $habit" + editedFields?.let { " ($it)" }.orEmpty()
        ChangeAction.ARCHIVE_HABIT -> "Archive $habit"
        ChangeAction.RESTORE_HABIT -> "Restore $habit"
        null -> "Change $id"
    }
}

private fun ChangeEntity.entryTitle(habit: String): String = when {
    numericValue != null -> "Set $habit to ${listOfNotNull(formatEditableValue(numericValue), unit).joinToString(" ")}"
    state == EntryState.SKIPPED -> "Mark $habit as skipped"
    state == EntryState.COMPLETED -> "Mark $habit as done"
    else -> "Log $habit"
}

private fun ChangeEntity.reasonText(reason: SkipReason): String = when (reason) {
    SkipReason.INVALID -> "It has a mistake: ${detail.orEmpty()}"
    SkipReason.UNKNOWN_HABIT -> "This phone has no such habit"
    SkipReason.HABIT_EXISTS -> "The habit is already on this phone"
    SkipReason.HABIT_ARCHIVED -> "The habit is archived"
    SkipReason.WRONG_KIND -> "It doesn't fit this kind of habit"
    SkipReason.DATE_OUT_OF_RANGE -> "That day hasn't come yet, or is before the habit started"
    SkipReason.DIFFERENT_VALUE -> "This phone had something else"
    SkipReason.DECLINED -> "You kept this day"
}

private fun dayText(date: LocalDate, today: LocalDate): String = date.format(if (date.year == today.year) thisYear else otherYear)

private val thisYear = DateTimeFormatter.ofPattern("d MMM")
private val otherYear = DateTimeFormatter.ofPattern("d MMM yyyy")
