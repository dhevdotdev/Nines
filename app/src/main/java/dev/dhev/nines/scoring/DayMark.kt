package dev.dhev.nines.scoring

import java.time.LocalDate

/** How one Habit stood on one day of a short look-back window. */
enum class DayMark { NOT_TRACKED, COMPLETED, SKIPPED, OPEN }

/** The [days] days ending on [asOf], oldest first. Days before [createdDate] are [DayMark.NOT_TRACKED]. */
fun recentDayMarks(
    createdDate: LocalDate,
    entries: List<TimelineEntry>,
    asOf: LocalDate,
    days: Int = 7,
): List<DayMark> {
    val stateByDate = entries.associate { it.date to it.state }
    return (days - 1 downTo 0).map { back ->
        val date = asOf.minusDays(back.toLong())
        when {
            date.isBefore(createdDate) -> DayMark.NOT_TRACKED
            stateByDate[date] == TimelineEntryState.COMPLETED -> DayMark.COMPLETED
            stateByDate[date] == TimelineEntryState.SKIPPED -> DayMark.SKIPPED
            else -> DayMark.OPEN
        }
    }
}
