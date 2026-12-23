package dev.dhev.nines.data.sync

import dev.dhev.nines.data.HabitDetails
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.local.NinesDatabase
import dev.dhev.nines.data.local.entity.EntryEntity
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitEntity
import dev.dhev.nines.data.local.entity.SkipReason
import java.time.Clock
import java.time.LocalDate

internal sealed interface Outcome {
    data object Applied : Outcome

    data class Skipped(val reason: SkipReason, val detail: String? = null, val found: String? = null) : Outcome
}

/** Carries out one change if it still fits what the phone has. Call it inside a transaction. */
internal class HabitChanges(
    database: NinesDatabase,
    private val habits: HabitRepository,
    private val clock: Clock,
) {
    private val entries = database.entryDao()
    private val schedules = database.scheduleVersionDao()

    suspend fun carryOut(change: Change, habit: HabitEntity?): Outcome {
        val request = change.request
        return when {
            request is ChangeRequest.Invalid -> Outcome.Skipped(SkipReason.INVALID, detail = request.detail)
            request is ChangeRequest.AddHabit -> if (habit == null) add(checkNotNull(change.habit), request) else Outcome.Skipped(SkipReason.HABIT_EXISTS)
            habit == null -> Outcome.Skipped(SkipReason.UNKNOWN_HABIT)
            else -> carryOut(habit, request)
        }
    }

    private suspend fun carryOut(habit: HabitEntity, request: ChangeRequest): Outcome {
        val archived = habit.archivedAt != null
        when (request) {
            ChangeRequest.ArchiveHabit -> if (!archived) habits.archiveHabit(habit.id)
            ChangeRequest.RestoreHabit -> if (archived) habits.restoreHabit(habit.id)
            else -> return if (archived) Outcome.Skipped(SkipReason.HABIT_ARCHIVED) else carryOutOnActive(habit, request)
        }
        return Outcome.Applied
    }

    private suspend fun carryOutOnActive(habit: HabitEntity, request: ChangeRequest): Outcome = when (request) {
        is ChangeRequest.SetEntry -> changeDay(habit, request.date, request.from, request.to)
        is ChangeRequest.ClearEntry -> changeDay(habit, request.date, request.from, to = null)
        is ChangeRequest.EditHabit -> edit(habit, request)
        else -> error("Handled before: $request")
    }

    private suspend fun changeDay(habit: HabitEntity, date: LocalDate, from: EntryValue?, to: EntryValue?): Outcome {
        val started = habit.createdAt.atZone(clock.zone).toLocalDate()
        val entry = entries.entryOn(habit.id, date)
        return when {
            date.isBefore(started) || date.isAfter(LocalDate.now(clock)) -> Outcome.Skipped(SkipReason.DATE_OUT_OF_RANGE)

            to != null && !to.fits(habit.type) -> Outcome.Skipped(SkipReason.WRONG_KIND)

            entry.isAlready(to) -> Outcome.Applied

            !entry.matches(from) -> Outcome.Skipped(SkipReason.DIFFERENT_VALUE, found = entry?.toFound())

            else -> {
                if (to == null) habits.clearNumericEntry(habit.id, date) else write(habit.id, date, entry, to)
                Outcome.Applied
            }
        }
    }

    private suspend fun write(habitId: Long, date: LocalDate, existing: EntryEntity?, to: EntryValue) {
        when {
            to.numericValue != null -> habits.setNumericEntry(habitId, date, to.numericValue)
            to.state == EntryState.SKIPPED -> habits.setSkipped(habitId, date)
            existing?.state != EntryState.COMPLETED -> habits.toggleCompletion(habitId, date)
        }
        val written = entries.entryOn(habitId, date)
        if (to.hasNotes && written != null) entries.upsert(written.copy(notes = to.notes, updatedAt = clock.instant()))
    }

    private suspend fun add(uuid: String, request: ChangeRequest.AddHabit): Outcome {
        if (!fits(request.type, request.unit, request.schedule)) return Outcome.Skipped(SkipReason.WRONG_KIND)
        habits.createHabit(
            name = request.name,
            type = request.type,
            color = request.color,
            iconKey = request.iconKey,
            backgroundStyleKey = request.backgroundStyleKey,
            targetNumerator = request.schedule.targetNumerator,
            targetDenominator = request.schedule.targetDenominator,
            unit = request.unit,
            targetValue = request.schedule.targetValue,
            targetKind = request.schedule.targetKind,
            uuid = uuid,
        )
        return Outcome.Applied
    }

    private suspend fun edit(habit: HabitEntity, request: ChangeRequest.EditHabit): Outcome {
        val plan = request.planFor(habit, scheduleOf(habit.id))
        val schedule = plan.schedule
        return when {
            !fits(habit.type, plan.unit.takeIf { request.unit != null }, schedule) -> Outcome.Skipped(SkipReason.WRONG_KIND)

            plan.conflicts != null -> Outcome.Skipped(SkipReason.DIFFERENT_VALUE, found = plan.conflicts)

            else -> {
                habits.updateHabit(habit.id) {
                    HabitDetails(
                        name = plan.name,
                        color = plan.color,
                        iconKey = plan.iconKey,
                        backgroundStyleKey = plan.backgroundStyleKey,
                        unit = plan.unit,
                        frequency = HabitDetails.Frequency(schedule.targetNumerator, schedule.targetDenominator),
                        target = HabitDetails.Target(schedule.targetValue, schedule.targetKind),
                    )
                }
                Outcome.Applied
            }
        }
    }

    /** After a trip west, today can come before the first Schedule starts. */
    private suspend fun scheduleOf(habitId: Long): ScheduleValue {
        val version = schedules.versionEffectiveOn(habitId, LocalDate.now(clock)) ?: schedules.getVersions(habitId).firstOrNull()
        return version?.let { ScheduleValue(it.targetNumerator, it.targetDenominator, it.targetValue, it.targetKind) }
            ?: ScheduleValue(targetNumerator = 1, targetDenominator = 1, targetValue = null, targetKind = null)
    }
}
