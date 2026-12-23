package dev.dhev.nines.ui.habits

import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.todayFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.Clock

/** Today's active Habits, live, through the same projection the home list uses. */
@OptIn(ExperimentalCoroutinesApi::class)
fun HabitRepository.observeTodayHabitItems(clock: Clock): Flow<List<HabitListItem>> = clock.todayFlow().flatMapLatest { today ->
    observeActiveHabits().flatMapLatest { habits ->
        if (habits.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(habits.map { observeHabitSnapshot(it.id, flowOf(today), today) }) { snapshots ->
                snapshots.filterNotNull().mapNotNull(::habitListItemFromSnapshot)
            }
        }
    }
}
