package dev.dhev.nines.data.sync

import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind

/** Reads the fields of a new or edited Habit, and accepts only what the Habit editor offers. */
internal class HabitFieldsReader(private val looks: HabitLooks) {
    fun newHabit(fields: ChangeFields) = ChangeRequest.AddHabit(
        name = fields.text("name"),
        type = fields.oneOfOrNull("type", HabitType.entries) { it.name } ?: fields.invalid("type", "is missing"),
        unit = unit(fields, "unit"),
        color = if (fields.has("color")) color(fields, "color") else looks.defaultColor,
        iconKey = if (fields.has("iconKey")) iconKey(fields, "iconKey") else looks.defaultIconKey,
        backgroundStyleKey = backgroundStyleKey(fields, "backgroundStyleKey"),
        schedule = fields.objectOrNull("schedule")?.let(::newSchedule) ?: fields.invalid("schedule", "is missing"),
    )

    fun edits(fields: ChangeFields): ChangeRequest {
        if (fields.names.isEmpty()) throw InvalidChangeException("fields is empty")
        fields.names.find { it !in EDITABLE }?.let { fields.invalid(it, "can't be edited") }
        return ChangeRequest.EditHabit(
            name = edit(fields, "name", { it.textOrNull(FROM) }) { it.text(TO) },
            unit = edit(fields, "unit", { it.textOrNull(FROM) }) { unit(it, TO) },
            color = edit(fields, "color", { it.wholeOrNull(FROM) }) { color(it, TO) },
            iconKey = edit(fields, "iconKey", { it.textOrNull(FROM) }) { iconKey(it, TO) },
            backgroundStyleKey = edit(fields, "backgroundStyleKey", { it.textOrNull(FROM) }) { backgroundStyleKey(it, TO) },
            schedule = edit(fields, "schedule", { it.objectOrNull(FROM)?.let(::schedule) }) { field ->
                field.objectOrNull(TO)?.let(::newSchedule) ?: field.invalid(TO, "is missing")
            },
        )
    }

    private fun <T> edit(fields: ChangeFields, name: String, from: (ChangeFields) -> T?, to: (ChangeFields) -> T): Edit<T>? {
        if (!fields.has(name)) return null
        val field = fields.objectOrNull(name)?.takeIf { it.has(TO) } ?: fields.invalid(name, "needs from and to")
        return Edit(from(field), to(field))
    }

    private fun schedule(fields: ChangeFields) = ScheduleValue(
        targetNumerator = fields.whole("targetNumerator"),
        targetDenominator = fields.whole("targetDenominator"),
        targetValue = fields.numberOrNull("targetValue"),
        targetKind = fields.oneOfOrNull("targetKind", TargetKind.entries) { it.name },
    )

    /** Only the Schedules the editor offers, so the user can still edit the Habit. */
    private fun newSchedule(fields: ChangeFields): ScheduleValue {
        val schedule = schedule(fields)
        val times = schedule.targetNumerator
        val days = schedule.targetDenominator
        val offered = (days == DAYS_IN_WEEK && times in 1..DAYS_IN_WEEK) || (times == 1 && days in 1..MAX_DAYS)
        if (!offered) fields.invalid("targetNumerator", "and targetDenominator can't be $times and $days")
        if ((schedule.targetValue ?: 0.0) < 0) fields.invalid("targetValue", "can't be negative")
        if ((schedule.targetValue == null) != (schedule.targetKind == null)) fields.invalid("targetValue", "and targetKind go together")
        return schedule
    }

    private fun unit(fields: ChangeFields, name: String): String? = fields.textOrNull(name)?.ifBlank { null }

    private fun color(fields: ChangeFields, name: String): Int = fields.whole(name).also {
        if (it ushr ALPHA_SHIFT != OPAQUE) fields.invalid(name, "is not an opaque color")
    }

    private fun iconKey(fields: ChangeFields, name: String): String = fields.oneOfOrNull(name, looks.iconKeys) { it } ?: fields.invalid(name, "is missing")

    private fun backgroundStyleKey(fields: ChangeFields, name: String): String? = fields.oneOfOrNull(name, looks.backgroundStyleKeys) { it }

    private companion object {
        const val FROM = "from"
        const val TO = "to"
        const val DAYS_IN_WEEK = 7
        const val MAX_DAYS = 30
        const val ALPHA_SHIFT = 24
        const val OPAQUE = 0xFF
        val EDITABLE = setOf("name", "unit", "color", "iconKey", "backgroundStyleKey", "schedule")
    }
}
