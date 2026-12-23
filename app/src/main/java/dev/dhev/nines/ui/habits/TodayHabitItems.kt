package dev.dhev.nines.ui.habits

import dev.dhev.nines.data.HabitRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import java.time.Clock
import java.time.LocalDate

/** One-shot read of today's active Habits through the same projection the home list uses. */
suspend fun HabitRepository.todayHabitItems(clock: Clock): List<HabitListItem> {
    val today = LocalDate.now(clock)
    return observeActiveHabits().first().mapNotNull { habit ->
        observeHabitSnapshot(habit.id, flowOf(today), today).first()?.let(::habitListItemFromSnapshot)
    }
}
