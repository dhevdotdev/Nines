package dev.dhev.nines.data.sync

import dev.dhev.nines.data.local.entity.EntryEntity
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitEntity
import dev.dhev.nines.data.local.entity.HabitType
import org.json.JSONObject
import java.time.LocalDate

internal val ChangeRequest.date: LocalDate?
    get() = when (this) {
        is ChangeRequest.SetEntry -> date
        is ChangeRequest.ClearEntry -> date
        else -> null
    }

internal fun EntryValue.fits(type: HabitType): Boolean = when (type) {
    HabitType.BOOLEAN -> numericValue == null && state != EntryState.IN_PROGRESS
    HabitType.NUMERICAL -> numericValue != null || state == EntryState.SKIPPED
}

internal fun fits(type: HabitType, unit: String?, schedule: ScheduleValue): Boolean = when (type) {
    HabitType.BOOLEAN -> unit == null && schedule.targetValue == null
    HabitType.NUMERICAL -> schedule.targetValue != null
}

/** The state is left out for a value, because Nines works it out. */
internal fun EntryEntity?.isAlready(to: EntryValue?): Boolean = when {
    this == null || to == null -> this == null && to == null
    to.hasNotes && notes != to.notes -> false
    to.numericValue != null -> state != EntryState.SKIPPED && numericValue == to.numericValue
    else -> state == to.state
}

internal fun EntryEntity?.matches(from: EntryValue?): Boolean = when {
    this == null || from == null -> this == null && from == null
    from.hasNotes && notes != from.notes -> false
    from.state != null && state != from.state -> false
    else -> numericValue == from.numericValue
}

internal fun EntryEntity.toFound(): String = JSONObject()
    .put("state", state.name)
    .put("numericValue", numericValue ?: JSONObject.NULL)
    .put("notes", notes ?: JSONObject.NULL)
    .toString()

internal val ChangeRequest.EditHabit.fieldNames: List<String>
    get() = listOfNotNull(
        name?.let { "name" },
        unit?.let { "unit" },
        color?.let { "color" },
        iconKey?.let { "icon" },
        backgroundStyleKey?.let { "background" },
        schedule?.let { "schedule" },
    )

/** The Habit after an edit. [conflicts] holds, as JSON, the fields that are neither what the change expects nor what it asks for. */
internal class EditPlan(
    val name: String,
    val unit: String?,
    val color: Int,
    val iconKey: String,
    val backgroundStyleKey: String?,
    val schedule: ScheduleValue,
    val conflicts: String?,
)

internal fun ChangeRequest.EditHabit.planFor(habit: HabitEntity, current: ScheduleValue): EditPlan {
    val conflicts = JSONObject()

    fun <T> settle(field: String, edit: Edit<T>?, now: T, toJson: (T) -> Any? = { it }): T {
        if (edit == null) return now
        if (now != edit.from && now != edit.to) conflicts.put(field, toJson(now) ?: JSONObject.NULL)
        return edit.to
    }
    return EditPlan(
        name = settle("name", name, habit.name),
        unit = settle("unit", unit, habit.unit),
        color = settle("color", color, habit.color),
        iconKey = settle("iconKey", iconKey, habit.iconKey),
        backgroundStyleKey = settle("backgroundStyleKey", backgroundStyleKey, habit.backgroundStyleKey),
        schedule = settle("schedule", schedule, current) { it.toJson() },
        conflicts = conflicts.takeIf { it.length() > 0 }?.toString(),
    )
}

private fun ScheduleValue.toJson(): JSONObject = JSONObject()
    .put("targetNumerator", targetNumerator)
    .put("targetDenominator", targetDenominator)
    .put("targetValue", targetValue ?: JSONObject.NULL)
    .put("targetKind", targetKind?.name ?: JSONObject.NULL)
