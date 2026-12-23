package dev.dhev.nines.scoring

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreaksTest {
    /** A Wednesday; its week runs Sunday the 20th to Saturday the 26th. */
    private val today = LocalDate.of(2026, 12, 23)
    private val sunday = LocalDate.of(2026, 12, 20)
    private val fourAWeek = ScheduleTarget(4, 7)

    private fun week(weeksAgo: Long, vararg days: Long) = days.map { sunday.minusWeeks(weeksAgo).plusDays(it) }

    private fun analyze(
        done: List<LocalDate>,
        start: LocalDate = sunday.minusWeeks(8),
        end: LocalDate = today,
        targetOn: (LocalDate) -> ScheduleTarget = { fourAWeek },
    ) = analyzeHabitRuns(done.toSet(), start, end, targetOn)

    @Test
    fun `rest days never break a weekly habit that hits its target`() {
        val done = (1L..5L).flatMap { week(it, 1, 2, 4, 6) } + week(0, 1)

        val analysis = analyze(done)

        assertEquals(StreakUnit.WEEKS, analysis.streakUnit)
        assertEquals(5, analysis.currentStreak)
    }

    @Test
    fun `the week in progress counts once its target is met`() {
        val done = week(1, 0, 1, 2, 3) + week(0, 0, 1, 2, 3)

        assertEquals(2, analyze(done).currentStreak)
    }

    @Test
    fun `a week short of its target ends the streak`() {
        val done = week(4, 0, 1, 2, 3) + week(3, 0, 1, 2, 3) + week(2, 0, 1, 2) + week(1, 3, 4, 5, 6)

        val analysis = analyze(done)

        assertEquals(1, analysis.currentStreak)
        assertEquals(listOf(2, 1), analysis.streakRuns.map { it.length })
    }

    @Test
    fun `missing all of last week leaves no current streak`() {
        assertEquals(0, analyze(week(2, 0, 1, 2, 3)).currentStreak)
    }

    @Test
    fun `raising the target midweek does not fail the weeks already kept`() {
        val raisedOn = sunday.minusWeeks(1).plusDays(4)
        val done = (1L..3L).flatMap { week(it, 0, 1, 2) }

        val analysis = analyze(done) { if (it.isBefore(raisedOn)) ScheduleTarget(3, 7) else ScheduleTarget(6, 7) }

        assertEquals(3, analysis.currentStreak)
    }

    @Test
    fun `every third day stays alive until a completion is overdue`() {
        val everyThird = { _: LocalDate -> ScheduleTarget(1, 3) }
        val done = listOf(9L, 6L, 3L).map { today.minusDays(it) }

        assertEquals(StreakUnit.DAYS, analyze(done, targetOn = everyThird).streakUnit)
        assertEquals("due today", 9, analyze(done, targetOn = everyThird).currentStreak)
        assertEquals("one day late", 0, analyze(done, end = today.plusDays(1), targetOn = everyThird).currentStreak)
        assertEquals("a finished run ends on its last completion", 7, analyze(done, end = today.plusDays(9), targetOn = everyThird).streakRuns.single().length)
    }

    @Test
    fun `a weekly habit has a gap only when the rest is longer than two kept weeks allow`() {
        val keptWithSixDaysOff = week(3, 0, 1, 2, 3) + week(2, 3, 4, 5, 6) + week(1, 0, 1, 2, 3)
        val sevenDaysOff = week(3, 0, 1, 2, 3) + week(2, 4, 5, 6) + week(1, 0, 1, 2, 3)
        val start = sunday.minusWeeks(3)
        val end = sunday.minusWeeks(1).plusDays(3)

        assertEquals(emptyList<Int>(), analyze(keptWithSixDaysOff, start, end).gapRuns.map { it.length })
        assertEquals(listOf(7), analyze(sevenDaysOff, start, end).gapRuns.map { it.length })
    }

    @Test
    fun `every third day allows two days off`() {
        val everyThird = { _: LocalDate -> ScheduleTarget(1, 3) }
        val done = listOf(10L, 7L, 3L, 0L).map { today.minusDays(it) }

        assertEquals(listOf(3), analyze(done, start = today.minusDays(10), targetOn = everyThird).gapRuns.map { it.length })
    }

    @Test
    fun `daily streaks still count consecutive days`() {
        val done = listOf(5L, 4L, 2L, 1L, 0L).map { today.minusDays(it) }

        val analysis = analyze(done) { ScheduleTarget.DAILY }

        assertEquals(3, analysis.currentStreak)
        assertEquals(listOf(2, 3), analysis.streakRuns.map { it.length })
    }
}
