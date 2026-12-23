package dev.dhev.nines.scoring

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/**
 * Runs of time in which the Schedule was kept, oldest first, each day or week judged against the
 * Schedule in force then. Rest the Schedule allows never breaks a run.
 */
fun computeScheduleStreakRuns(
    completedDates: Set<LocalDate>,
    startDate: LocalDate,
    endDate: LocalDate,
    targetOn: (LocalDate) -> ScheduleTarget,
): List<StreakRun> = when (streakUnitFor(targetOn(endDate))) {
    StreakUnit.WEEKS -> weekRuns(completedDates, startDate, endDate, targetOn)
    StreakUnit.DAYS -> dayRuns(completedDates, startDate, endDate, targetOn)
}

/** Sunday to Saturday, the same week the day rail shows. */
private fun weekStart(date: LocalDate): LocalDate = date.minusDays(date.dayOfWeek.value.toLong() % DAYS_IN_WEEK)

private fun weekRuns(
    completedDates: Set<LocalDate>,
    startDate: LocalDate,
    endDate: LocalDate,
    targetOn: (LocalDate) -> ScheduleTarget,
): List<StreakRun> {
    val runs = mutableListOf<StreakRun>()
    var week = weekStart(startDate)
    while (!week.isAfter(endDate)) {
        val first = maxOf(week, startDate)
        val last = minOf(week.plusDays(DAYS_IN_WEEK - 1L), endDate)
        val days = daysBetween(first, last)
        // A Schedule raised midweek must not fail a week that kept the one it started with.
        val needed = days.minOf { ceil(targetOn(it).frequency * DAYS_IN_WEEK - ROUNDING).toInt() }
        if (days.count { it in completedDates } >= needed) {
            val previous = runs.lastOrNull()
            if (previous != null && previous.end == week.minusDays(1)) {
                runs[runs.lastIndex] = StreakRun(previous.start, last, previous.length + 1)
            } else {
                runs += StreakRun(first, last, 1)
            }
        }
        week = week.plusDays(DAYS_IN_WEEK.toLong())
    }
    return runs
}

/** A day is kept when the Schedule's own window ending on it holds enough completions. */
private fun dayRuns(
    completedDates: Set<LocalDate>,
    startDate: LocalDate,
    endDate: LocalDate,
    targetOn: (LocalDate) -> ScheduleTarget,
): List<StreakRun> {
    val kept = daysBetween(startDate, endDate).filterTo(mutableSetOf()) { date ->
        val target = targetOn(date)
        (0L until target.denominator).count { date.minusDays(it) in completedDates } >= target.numerator
    }
    return computeStreakRuns(kept, startDate, endDate).mapNotNull { run ->
        // Once a run is over, the rest days after its last completion led nowhere.
        val over = run.end.isBefore(endDate.minusDays(1))
        val end = if (over) generateSequence(run.end) { it.minusDays(1) }.first { it in completedDates } else run.end
        if (end.isBefore(run.start)) null else StreakRun(run.start, end, ChronoUnit.DAYS.between(run.start, end).toInt() + 1)
    }
}

/** Runs of days without a completion that are longer than any rest the Schedule in force allows. */
fun computeScheduleGapRuns(
    completedDates: Set<LocalDate>,
    startDate: LocalDate,
    endDate: LocalDate,
    targetOn: (LocalDate) -> ScheduleTarget,
): List<StreakRun> = computeGapRuns(completedDates, startDate, endDate).filter { gap ->
    gap.length > daysBetween(gap.start, gap.end).maxOf { longestRest(targetOn(it)) }
}

/**
 * The most days off in a row that still keep [target]. Weeks are kept one by one, so a week's rest
 * days can sit at its end and the next week's at its start.
 */
private fun longestRest(target: ScheduleTarget): Int {
    val restDays = target.denominator - target.numerator
    return if (streakUnitFor(target) == StreakUnit.WEEKS) 2 * restDays else restDays
}

/** Length of the run still alive on [endDate]. The day or week in progress cannot have failed yet. */
fun currentScheduleStreak(
    runs: List<StreakRun>,
    endDate: LocalDate,
    unit: StreakUnit,
): Int {
    val last = runs.lastOrNull() ?: return 0
    val oldestAliveEnd = when (unit) {
        StreakUnit.DAYS -> endDate.minusDays(1)
        StreakUnit.WEEKS -> weekStart(endDate).minusDays(1)
    }
    return if (last.end.isBefore(oldestAliveEnd)) 0 else last.length
}

private fun daysBetween(first: LocalDate, last: LocalDate): List<LocalDate> = (first.toEpochDay()..last.toEpochDay()).map(LocalDate::ofEpochDay)

/** Keeps `4.0 / 7 * 7` from rounding up to five. */
private const val ROUNDING = 1e-9
