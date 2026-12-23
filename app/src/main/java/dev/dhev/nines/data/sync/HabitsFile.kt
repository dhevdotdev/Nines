package dev.dhev.nines.data.sync

import dev.dhev.nines.data.backup.BackupCodec
import dev.dhev.nines.data.backup.BackupEntry
import dev.dhev.nines.data.backup.BackupHabit
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.toFrequencyTargetKind
import dev.dhev.nines.data.toTimelineKind
import dev.dhev.nines.scoring.HabitTimeline
import dev.dhev.nines.scoring.HabitTimelineInput
import dev.dhev.nines.scoring.ScheduleTarget
import dev.dhev.nines.scoring.TimelineEntry
import dev.dhev.nines.scoring.TimelineEntryState
import dev.dhev.nines.scoring.TimelineSchedule
import dev.dhev.nines.scoring.buildHabitTimeline
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

/**
 * The file Nines keeps up to date with every Habit. [writer] names the phone that saves it, and
 * changes each time a phone starts using the file. The format is documented in `docs/habits-file.md`.
 */
data class HabitsFile(
    val writer: String,
    val savedAt: Instant,
    val habits: List<BackupHabit>,
    val changes: ChangesReport? = null,
)

sealed interface HabitsFileContents {
    data class Readable(val file: HabitsFile) : HabitsFileContents

    data object Empty : HabitsFileContents

    data object NewerVersion : HabitsFileContents

    data object Export : HabitsFileContents

    data object Unknown : HabitsFileContents
}

object HabitsFileCodec {
    /** Ten Habits logged every day take about 1 MB a year. */
    const val MAX_BYTES = 32 * 1024 * 1024

    private const val FORMAT = "nines-habits"
    private const val EXPORT_FORMAT = "nines-export"
    private const val VERSION = 1
    private const val ABOUT = "Nines replaces this file each time it saves, so changes made here are lost."
    private const val INDENT = 2
    private const val SCORE_DECIMALS = 4

    /** Score and Streak are worked out for [today] and written for readers only; [decode] ignores them. */
    fun encode(file: HabitsFile, today: LocalDate, zone: ZoneId): String = JSONObject()
        .put("format", FORMAT)
        .put("version", VERSION)
        .put("about", ABOUT)
        .put("writer", file.writer)
        .put("savedAt", file.savedAt.toString())
        .put("timeZone", zone.id)
        .put("scoresFor", today.toString())
        .put("habits", JSONArray(file.habits.map { encodeHabit(it, today, zone) }))
        .apply { file.changes?.let { put("changes", encodeReport(it)) } }
        .toString(INDENT)

    fun decode(text: String): HabitsFileContents {
        if (text.isBlank()) return HabitsFileContents.Empty
        return try {
            val root = wholeJsonObject(text)
            when {
                root.optString("format") == EXPORT_FORMAT -> HabitsFileContents.Export
                root.optString("format") != FORMAT -> HabitsFileContents.Unknown
                root.getInt("version") > VERSION -> HabitsFileContents.NewerVersion
                else -> HabitsFileContents.Readable(decodeFile(root))
            }
        } catch (_: JSONException) {
            HabitsFileContents.Unknown
        } catch (_: DateTimeParseException) {
            HabitsFileContents.Unknown
        } catch (_: IllegalArgumentException) {
            HabitsFileContents.Unknown
        }
    }

    private fun decodeFile(root: JSONObject): HabitsFile {
        val habits = root.getJSONArray("habits")
        return HabitsFile(
            writer = root.getString("writer"),
            savedAt = Instant.parse(root.getString("savedAt")),
            habits = List(habits.length()) { BackupCodec.decodeHabit(habits.getJSONObject(it)) },
            changes = root.optJSONObject("changes")?.let(::decodeReport),
        )
    }

    private fun encodeHabit(habit: BackupHabit, today: LocalDate, zone: ZoneId): JSONObject {
        val timeline = if (habit.archivedAt == null) habit.timelineOn(today, zone) else null
        return BackupCodec.encodeHabit(habit)
            .put("score", timeline?.score?.let(::rounded) ?: JSONObject.NULL)
            .put("streak", timeline?.currentStreak ?: JSONObject.NULL)
            .put("streakUnit", timeline?.streakUnit?.name ?: JSONObject.NULL)
    }

    private fun rounded(score: Double): Double = BigDecimal(score).setScale(SCORE_DECIMALS, RoundingMode.HALF_UP).toDouble()
}

private fun BackupHabit.timelineOn(today: LocalDate, zone: ZoneId): HabitTimeline = buildHabitTimeline(
    HabitTimelineInput(
        kind = type.toTimelineKind(),
        createdDate = createdAt.atZone(zone).toLocalDate(),
        selectedDate = today,
        entries = entries.map { it.toTimelineEntry() },
        schedules = schedule.mapIndexed { index, version ->
            TimelineSchedule(
                effectiveFromDate = version.effectiveFrom,
                target = ScheduleTarget(version.targetNumerator, version.targetDenominator),
                targetValue = version.targetValue,
                targetKind = version.targetKind.toFrequencyTargetKind(),
                versionOrder = index.toLong(),
            )
        },
    ),
)

private fun BackupEntry.toTimelineEntry() = TimelineEntry(
    date = date,
    state = when (state) {
        EntryState.COMPLETED -> TimelineEntryState.COMPLETED
        EntryState.SKIPPED -> TimelineEntryState.SKIPPED
        EntryState.IN_PROGRESS -> TimelineEntryState.IN_PROGRESS
    },
    numericValue = numericValue,
    createdAt = createdAt,
    tzOffsetMinutes = tzOffsetMinutes,
)

/** Whether these Habits hold a Habit or Entry that [phone] lacks, different details of one it has, or a later edit of an Entry. */
fun List<BackupHabit>.holdMoreThan(phone: List<BackupHabit>): Boolean {
    val onPhone = phone.associateBy { it.uuid }
    return any { habit ->
        val known = onPhone[habit.uuid] ?: return@any true
        if (habit.details() != known.details()) return@any true
        val knownEntries = known.entries.associateBy { it.date }
        habit.entries.any { entry ->
            val same = knownEntries[entry.date]
            same == null || entry.updatedAt.isAfter(same.updatedAt)
        }
    }
}

private fun BackupHabit.details(): BackupHabit = copy(entries = emptyList())
