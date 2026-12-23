package dev.dhev.nines.ui.habits

import dev.dhev.nines.scoring.DayMark
import java.time.LocalDate

private const val WINDOW_DAYS = 7

/**
 * The share of tracked habits completed on each of the last seven days, ending [today].
 * A day nobody tracked, or where every habit was skipped, has no entry.
 */
fun dayProgressFor(habits: List<HabitListItem>, today: LocalDate): Map<LocalDate, Float> {
    val marksByHabit = habits.map { it.recentDays }.filter { it.size == WINDOW_DAYS }
    return (0 until WINDOW_DAYS).mapNotNull { index ->
        val marks = marksByHabit.map { it[index] }.filter { it == DayMark.COMPLETED || it == DayMark.OPEN }
        if (marks.isEmpty()) {
            null
        } else {
            today.minusDays((WINDOW_DAYS - 1 - index).toLong()) to marks.count { it == DayMark.COMPLETED }.toFloat() / marks.size
        }
    }.toMap()
}
