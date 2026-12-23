package dev.dhev.nines.ui.habits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.dhev.nines.scoring.DayMark
import dev.dhev.nines.ui.theme.Spacing
import dev.dhev.nines.ui.theme.rememberHabitColors
import java.time.LocalDate
import java.time.format.TextStyle

private const val WEEK_DAYS = 7

/**
 * The last seven days at a glance: one column per day, one dot per habit in that habit's own
 * colour. Filled is done, a ring is still open, a small dash-dot is skipped. Tapping a column
 * browses to that day, the same as the day rail.
 */
@Composable
internal fun WeekGlance(
    habits: List<HabitListItem>,
    today: LocalDate,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tracked = habits.filter { it.recentDays.size == WEEK_DAYS }
    if (tracked.isEmpty()) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Text(
                text = "Last 7 days",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = Spacing.small),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(WEEK_DAYS) { index ->
                    val date = today.minusDays((WEEK_DAYS - 1 - index).toLong())
                    WeekGlanceColumn(
                        date = date,
                        isToday = date == today,
                        isSelected = date == selectedDate,
                        habits = tracked,
                        index = index,
                        onClick = { onSelectDate(date) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekGlanceColumn(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    habits: List<HabitListItem>,
    index: Int,
    onClick: () -> Unit,
) {
    val marks = habits.map { it.recentDays[index] }
    val done = marks.count { it == DayMark.COMPLETED }
    val total = marks.count { it != DayMark.NOT_TRACKED }
    val locale = LocalConfiguration.current.locales[0]
    val dayName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    val description = "$dayName ${date.dayOfMonth}: $done of $total done"
    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
            }
            .padding(horizontal = Spacing.small, vertical = Spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Column(
            modifier = Modifier.clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            habits.forEachIndexed { habitIndex, habit ->
                HabitDot(mark = marks[habitIndex], seed = Color(habit.color))
            }
            Text(
                text = dayName.take(1).uppercase(),
                style = if (isToday) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HabitDot(mark: DayMark, seed: Color) {
    val accent = rememberHabitColors(seed).accent
    val size = 12.dp
    when (mark) {
        DayMark.COMPLETED -> Box(Modifier.size(size).clip(CircleShape).background(accent))

        DayMark.OPEN -> Box(
            Modifier.size(size).border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant), CircleShape),
        )

        DayMark.SKIPPED -> Box(
            Modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
        }

        DayMark.NOT_TRACKED -> Box(Modifier.size(size))
    }
}
