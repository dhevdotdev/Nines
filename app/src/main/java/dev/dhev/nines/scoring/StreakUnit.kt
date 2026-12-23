package dev.dhev.nines.scoring

/** What a Streak's length counts. */
enum class StreakUnit { DAYS, WEEKS }

internal const val DAYS_IN_WEEK = 7

/** A "times per week" Schedule is kept week by week; every other Schedule is kept day by day. */
fun streakUnitFor(target: ScheduleTarget): StreakUnit = if (target.denominator == DAYS_IN_WEEK) StreakUnit.WEEKS else StreakUnit.DAYS
