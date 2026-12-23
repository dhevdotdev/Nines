package dev.dhev.nines.ui.habits

import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind
import dev.dhev.nines.scoring.DayMark
import dev.dhev.nines.scoring.FrequencyProgress
import dev.dhev.nines.scoring.StreakUnit
import java.time.LocalDate
import java.time.LocalTime

/** One day in a habit's detailed history. [state] is null when no entry was logged. */
data class DayCell(
    val date: LocalDate,
    val state: EntryState?,
    val isToday: Boolean,
    val numericValue: Double? = null,
)

data class HabitListItem(
    val id: Long,
    val name: String,
    val color: Int,
    val iconKey: String,
    val backgroundStyleKey: String? = null,
    val type: HabitType,
    /** Whether this habit is completed on [HabitsUiState.selectedDate] — not necessarily today. */
    val completed: Boolean,
    val currentScore: Double,
    val currentStreak: Int = 0,
    val streakUnit: StreakUnit = StreakUnit.DAYS,
    val currentValue: Double? = null,
    val targetValue: Double? = null,
    val targetKind: TargetKind? = null,
    val unit: String? = null,
    val targetNumerator: Int = 1,
    val targetDenominator: Int = 1,
    val frequencyProgress: FrequencyProgress? = null,
    val reminderTime: LocalTime? = null,
    /** The last seven days ending today, oldest first, independent of the browsed date. */
    val recentDays: List<DayMark> = emptyList(),
)

data class HabitsUiState(
    val habits: List<HabitListItem> = emptyList(),
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = today,
    val demoDataAvailable: Boolean = false,
)

sealed interface HabitsAction {
    data class SelectDate(
        val date: LocalDate,
    ) : HabitsAction

    data class ToggleHabit(
        val habitId: Long,
    ) : HabitsAction

    data class IncrementHabit(
        val habitId: Long,
        val delta: Double,
    ) : HabitsAction

    data class SetNumericValue(
        val habitId: Long,
        val value: Double,
    ) : HabitsAction

    data class ClearNumericEntry(
        val habitId: Long,
        val date: LocalDate,
        val value: Double,
    ) : HabitsAction

    data class UndoClearNumericEntry(
        val habitId: Long,
        val date: LocalDate,
        val value: Double,
    ) : HabitsAction

    data class CreateHabit(
        val name: String,
        val color: Int,
        val iconKey: String,
        val backgroundStyleKey: String? = null,
        val type: HabitType,
        val targetNumerator: Int = 1,
        val targetDenominator: Int = 1,
        val targetValue: Double? = null,
        val targetKind: TargetKind? = null,
        val unit: String? = null,
        val reminderTime: LocalTime? = null,
    ) : HabitsAction

    data class UpdateHabit(
        val habitId: Long,
        val name: String,
        val color: Int,
        val iconKey: String,
        val backgroundStyleKey: String? = null,
        val targetNumerator: Int = 1,
        val targetDenominator: Int = 1,
        val targetValue: Double? = null,
        val targetKind: TargetKind? = null,
        val unit: String? = null,
        val reminderTime: LocalTime? = null,
    ) : HabitsAction

    data class DeleteHabit(
        val habitId: Long,
    ) : HabitsAction

    data class ReorderHabits(
        val orderedIds: List<Long>,
    ) : HabitsAction

    /** Debug-only: long-press the "Nines" title to insert a fixed set of demo habits/history
     * directly through the repository — a stand-in for adb-based DB reseeding, which this
     * device's storage permissions block (run-as can list but not read /sdcard file contents). */
    data object SeedDemoData : HabitsAction
}
