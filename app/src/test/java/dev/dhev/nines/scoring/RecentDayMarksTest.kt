package dev.dhev.nines.scoring

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RecentDayMarksTest {
    private val today = LocalDate.of(2026, 12, 23)

    private fun entry(daysAgo: Long, state: TimelineEntryState) = TimelineEntry(today.minusDays(daysAgo), state)

    @Test
    fun `marks run oldest first and end on the as-of day`() {
        val marks = recentDayMarks(
            createdDate = today.minusDays(30),
            entries = listOf(
                entry(0, TimelineEntryState.COMPLETED),
                entry(2, TimelineEntryState.SKIPPED),
                entry(6, TimelineEntryState.COMPLETED),
                entry(4, TimelineEntryState.IN_PROGRESS),
            ),
            asOf = today,
        )
        assertEquals(
            listOf(
                DayMark.COMPLETED,
                DayMark.OPEN,
                DayMark.OPEN,
                DayMark.OPEN,
                DayMark.SKIPPED,
                DayMark.OPEN,
                DayMark.COMPLETED,
            ),
            marks,
        )
    }

    @Test
    fun `days before the habit existed are not tracked`() {
        val marks = recentDayMarks(createdDate = today.minusDays(2), entries = emptyList(), asOf = today)
        assertEquals(List(4) { DayMark.NOT_TRACKED } + List(3) { DayMark.OPEN }, marks)
    }
}
