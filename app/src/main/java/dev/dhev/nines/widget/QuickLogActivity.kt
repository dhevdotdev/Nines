package dev.dhev.nines.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.dhev.nines.data.AppearancePreferences
import dev.dhev.nines.data.AppearancePreferencesStore
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.ui.habits.HabitListItem
import dev.dhev.nines.ui.habits.NumericEntryEditor
import dev.dhev.nines.ui.habits.observeTodayHabitItems
import dev.dhev.nines.ui.theme.NinesTheme
import dev.dhev.nines.ui.theme.rememberHabitColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.time.Clock
import java.time.LocalDate

/**
 * The widget's measurable-Habit editor: the app's own [NumericEntryEditor] as a compact sheet over the
 * launcher. Dragging it to the top opens the full app on that Habit; dismissing returns to the launcher.
 */
class QuickLogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
        if (habitId < 0L) {
            finish()
            return
        }
        setContent {
            val appearanceStore = koinInject<AppearancePreferencesStore>()
            val appearance by appearanceStore.appearance.collectAsStateWithLifecycle(initialValue = AppearancePreferences())
            val repository = koinInject<HabitRepository>()
            val clock = koinInject<Clock>()
            val scope = rememberCoroutineScope()
            val item by produceState<HabitListItem?>(initialValue = null, habitId) {
                val habit = repository.observeTodayHabitItems(clock).first().firstOrNull { it.id == habitId }
                // A stale widget row can point at a Habit that has since been archived.
                if (habit?.type == HabitType.NUMERICAL) value = habit else finish()
            }
            NinesTheme(colorSource = appearance.colorSource, customSeedArgb = appearance.customSeedArgb) {
                val habit = item
                if (habit != null) {
                    val today = LocalDate.now(clock)
                    NumericEntryEditor(
                        habitName = habit.name,
                        iconKey = habit.iconKey,
                        colors = rememberHabitColors(Color(habit.color)),
                        initialValue = habit.currentValue,
                        targetValue = habit.targetValue,
                        targetKind = habit.targetKind,
                        unit = habit.unit,
                        selectedDate = today,
                        onConfirm = { value ->
                            scope.launch {
                                repository.setNumericEntry(habitId, today, value)
                                finish()
                            }
                        },
                        onClear = {
                            scope.launch {
                                repository.clearNumericEntry(habitId, today)
                                finish()
                            }
                        },
                        onExpand = {
                            startActivity(openAppIntent(habitId))
                            finish()
                        },
                        onDismiss = ::finish,
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_HABIT_ID = "dev.dhev.nines.widget.HABIT_ID"
    }
}
