package dev.dhev.nines.ui

import dev.dhev.nines.appearance.AppColorSource
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind
import dev.dhev.nines.data.sync.ChangesFileProblem
import dev.dhev.nines.data.sync.HabitsFileProblem
import dev.dhev.nines.scoring.DayMark
import dev.dhev.nines.scoring.FrequencyProgress
import dev.dhev.nines.scoring.FrequencyTargetKind
import dev.dhev.nines.scoring.StreakRun
import dev.dhev.nines.scoring.StreakUnit
import dev.dhev.nines.ui.habits.DayCell
import dev.dhev.nines.ui.habits.HabitDetailUiState
import dev.dhev.nines.ui.habits.HabitListItem
import dev.dhev.nines.ui.habits.HabitsUiState
import dev.dhev.nines.ui.settings.AppearanceUiState
import dev.dhev.nines.ui.settings.ArchivedHabitItem
import dev.dhev.nines.ui.settings.ArchivedHabitsUiState
import dev.dhev.nines.ui.settings.ChangeItem
import dev.dhev.nines.ui.settings.ChangesFileItem
import dev.dhev.nines.ui.settings.ChangesUiState
import dev.dhev.nines.ui.settings.HabitsFileItem
import dev.dhev.nines.ui.settings.SyncUiState
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

/** Fixed, realistic content for [ScreenMatrixTest], so renders compare across runs. */
object RenderData {
    val today: LocalDate = LocalDate.of(2026, 11, 11)

    private val habits =
        listOf(
            HabitListItem(
                id = 1, name = "Meditate", color = 0xFF00897B.toInt(), iconKey = "meditate",
                backgroundStyleKey = "waves", type = HabitType.BOOLEAN, completed = true,
                currentScore = 0.93, currentStreak = 21,
            ),
            HabitListItem(
                id = 2, name = "Read", color = 0xFFFB8C00.toInt(), iconKey = "book",
                backgroundStyleKey = "dots", type = HabitType.NUMERICAL, completed = false,
                currentScore = 0.78, currentStreak = 15, currentValue = 12.0, targetValue = 20.0,
                targetKind = TargetKind.AT_LEAST, unit = "pages",
            ),
            HabitListItem(
                id = 3, name = "Run", color = 0xFFE53935.toInt(), iconKey = "run",
                backgroundStyleKey = "peaks", type = HabitType.BOOLEAN, completed = false,
                currentScore = 0.42, currentStreak = 6, streakUnit = StreakUnit.WEEKS, targetNumerator = 3, targetDenominator = 7,
                frequencyProgress = FrequencyProgress(achieved = 2.0, target = 3.0, targetKind = FrequencyTargetKind.AT_LEAST),
            ),
            HabitListItem(
                id = 4, name = "Drink water", color = 0xFF039BE5.toInt(), iconKey = "water",
                backgroundStyleKey = "rings", type = HabitType.NUMERICAL, completed = false,
                currentScore = 0.61, currentStreak = 2, targetValue = 8.0, targetKind = TargetKind.AT_LEAST,
                unit = "glasses", reminderTime = LocalTime.of(9, 0),
            ),
            HabitListItem(
                id = 5,
                name = "Lights out by 11 and no phone in bed",
                color = 0xFF3949AB.toInt(),
                iconKey = "night",
                backgroundStyleKey = "stars",
                type = HabitType.BOOLEAN,
                completed = false,
                currentScore = 0.12,
            ),
            HabitListItem(
                id = 6, name = "Practice piano", color = 0xFFD81B60.toInt(), iconKey = "piano",
                backgroundStyleKey = "sparkle", type = HabitType.BOOLEAN, completed = true,
                currentScore = 1.0, currentStreak = 48,
            ),
        ).mapIndexed { index, habit -> habit.copy(recentDays = weekPattern(index)) }

    private fun weekPattern(index: Int): List<DayMark> {
        val patterns = listOf("XXXXXXX", "OXXOXXO", "OOXOOXO", "XOXXOXO", "OOOXOOO", "XXXXXXX")
        return patterns[index % patterns.size].map { if (it == 'X') DayMark.COMPLETED else DayMark.OPEN }
    }

    fun home(pastDay: Boolean = false) = HabitsUiState(
        habits = habits,
        isLoading = false,
        today = today,
        selectedDate = if (pastDay) today.minusDays(2) else today,
    )

    fun homeAllDone() = HabitsUiState(
        habits = habits.take(3).map { it.copy(completed = true, currentValue = it.targetValue) },
        isLoading = false,
        today = today,
    )

    fun homeEmpty() = HabitsUiState(habits = emptyList(), isLoading = false, today = today)

    fun homeLoading() = HabitsUiState(isLoading = true, today = today)

    private fun history(
        days: Int,
        rate: Float,
        streak: Int,
        numeric: Boolean = false,
    ): List<DayCell> {
        val random = Random(7)
        return (days - 1 downTo 0).map { ago ->
            val date = today.minusDays(ago.toLong())
            val done = ago in 1..streak || (ago > streak && random.nextFloat() < rate)
            DayCell(
                date = date,
                state = if (done) EntryState.COMPLETED else null,
                isToday = ago == 0,
                numericValue = if (numeric && done) (14 + random.nextInt(12)).toDouble() else null,
            )
        }
    }

    fun detailBoolean() = HabitDetailUiState(
        habitId = 1, today = today, name = "Meditate", iconKey = "meditate", backgroundStyleKey = "waves",
        color = 0xFF00897B.toInt(), type = HabitType.BOOLEAN, currentScore = 0.874, currentStreak = 21,
        bestStreak = 34, totalCompletions = 212, completed = false,
        topStreaks =
        listOf(
            StreakRun(today.minusDays(150), today.minusDays(117), 34),
            StreakRun(today.minusDays(21), today.minusDays(1), 21),
            StreakRun(today.minusDays(90), today.minusDays(78), 13),
        ),
        weekdayRates = listOf(0.92, 0.88, 0.95, 0.81, 0.7, 0.55, 0.62),
        momentumDeltaPoints = 4.2, typicalTimeOfDay = "Mornings",
        longestGap = StreakRun(today.minusDays(200), today.minusDays(195), 6),
        history = history(days = 290, rate = 0.7f, streak = 21),
        isLoading = false,
    )

    fun detailNumeric() = HabitDetailUiState(
        habitId = 2, today = today, name = "Read", iconKey = "book", backgroundStyleKey = "dots",
        color = 0xFFFB8C00.toInt(), type = HabitType.NUMERICAL, unit = "pages", currentScore = 0.78,
        currentStreak = 15, bestStreak = 22, totalCompletions = 140, currentValue = 12.0, targetValue = 20.0,
        targetKind = TargetKind.AT_LEAST,
        topStreaks = listOf(StreakRun(today.minusDays(60), today.minusDays(39), 22)),
        weekdayRates = listOf(0.7, 0.75, 0.8, 0.6, 0.5, 0.9, 0.95),
        momentumDeltaPoints = -2.5, numericTotal = 2_840.0, numericAverage = 18.4,
        recordProgressLabel = "Best day 42 pages",
        history = history(days = 180, rate = 0.75f, streak = 15, numeric = true),
        isLoading = false,
    )

    fun detailWeekly() = detailBoolean().copy(
        name = "Gym", iconKey = "fitness", color = 0xFFE53935.toInt(), backgroundStyleKey = "peaks",
        currentScore = 0.9971, currentStreak = 12, bestStreak = 14, streakUnit = StreakUnit.WEEKS,
        targetNumerator = 4, targetDenominator = 7, cycleCompletions = 3, cycleTarget = 4, cycleWindowDays = 7,
    )

    fun detailNew() = HabitDetailUiState(
        habitId = 3, today = today, name = "Run", iconKey = "run", backgroundStyleKey = "peaks",
        color = 0xFFE53935.toInt(), type = HabitType.BOOLEAN, currentScore = 0.0,
        targetNumerator = 3, targetDenominator = 7, cycleCompletions = 0, cycleTarget = 3, cycleWindowDays = 7,
        history = history(days = 3, rate = 0f, streak = 0),
        isLoading = false,
    )

    fun appearance() = AppearanceUiState(colorSource = AppColorSource.NINES)

    fun archived() = ArchivedHabitsUiState(
        archivedHabits =
        listOf(
            ArchivedHabitItem(10, "Journal", 0xFF6D4C41.toInt(), "book"),
            ArchivedHabitItem(11, "Cold shower", 0xFF00ACC1.toInt(), "water"),
        ),
        isLoading = false,
    )

    fun syncOff() = SyncUiState()

    fun syncOn() = SyncUiState(habitsFile = HabitsFileItem("nines-habits.json", "Drive", "Saved 2 minutes ago"))

    fun syncProblem(problem: HabitsFileProblem) = SyncUiState(habitsFile = syncOn().habitsFile?.copy(problem = problem))

    fun syncReplacedEdit() = SyncUiState(habitsFile = syncOn().habitsFile?.copy(replacedAnEdit = true))

    fun changesNone() = ChangesUiState(hasHabitsFile = true)

    fun changesOn() = ChangesUiState(
        hasHabitsFile = true,
        file = ChangesFileItem("nines-changes.json", "Drive", applied = 3, skipped = 1),
        changes = listOf(
            ChangeItem("4", "Set Read to 25 pages on 11 Nov", "Skipped. This phone had something else", isSkipped = true),
            ChangeItem("3", "Mark Run as done on 11 Nov", "Applied 2 minutes ago", isSkipped = false),
            ChangeItem("2", "Edit Drink water (name, schedule)", "Applied 1 day ago", isSkipped = false),
            ChangeItem("1", "Add Stretch", "Applied 3 days ago", isSkipped = false),
        ),
    )

    fun changesWaiting() = changesOn().copy(file = changesOn().file?.copy(clearsWaiting = 14, changesWaiting = 16))

    fun changesProblem(problem: ChangesFileProblem) = changesOn().copy(file = changesOn().file?.copy(problem = problem))

    fun archivedEmpty() = ArchivedHabitsUiState(isLoading = false)
}
