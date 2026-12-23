package dev.dhev.nines.ui.habits

import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.scoring.DayMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DayProgressTest {
    private val today = LocalDate.of(2026, 12, 23)

    private fun habit(id: Long, marks: String) = HabitListItem(
        id = id,
        name = "h$id",
        color = 0,
        iconKey = "x",
        type = HabitType.BOOLEAN,
        completed = false,
        currentScore = 0.0,
        recentDays = marks.map {
            when (it) {
                'X' -> DayMark.COMPLETED
                'o' -> DayMark.OPEN
                's' -> DayMark.SKIPPED
                else -> DayMark.NOT_TRACKED
            }
        },
    )

    @Test
    fun `progress is completed over tracked, with today last`() {
        val progress = dayProgressFor(listOf(habit(1, "XXXXXXo"), habit(2, "XoXXXXX"), habit(3, "-ooXXXX")), today)

        assertEquals(1f, progress.getValue(today.minusDays(6)), 0f)
        assertEquals(1f / 3f, progress.getValue(today.minusDays(5)), 0.001f)
        assertEquals(2f / 3f, progress.getValue(today.minusDays(1)), 0.001f)
        assertEquals(2f / 3f, progress.getValue(today), 0.001f)
    }

    @Test
    fun `days nobody tracked or everyone skipped have no progress`() {
        val progress = dayProgressFor(listOf(habit(1, "-ssXXXX"), habit(2, "-sXXXXX")), today)

        assertNull(progress[today.minusDays(6)])
        assertNull(progress[today.minusDays(5)])
        assertEquals(1f, progress.getValue(today.minusDays(4)), 0f)
    }

    @Test
    fun `no habits means no progress`() {
        assertEquals(emptyMap<LocalDate, Float>(), dayProgressFor(emptyList(), today))
    }
}
