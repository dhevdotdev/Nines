package dev.dhev.nines.ui.habits

import dev.dhev.nines.scoring.StreakUnit
import java.util.Locale
import kotlin.math.floor

private const val FINE_FROM = 99.0
private const val HIGHEST = 99.9

internal val StreakUnit.singular: String
    get() = when (this) {
        StreakUnit.DAYS -> "day"
        StreakUnit.WEEKS -> "week"
    }

/** "1 week", "12 weeks". */
internal fun streakLength(length: Int, unit: StreakUnit): String = "$length ${unit.singular}${if (length == 1) "" else "s"}"

/**
 * The Score as a percentage, always rounded down so it never claims more than was earned. From 99
 * it shows a decimal, and it stops at 99.9: a moving average only approaches 100.
 */
internal fun scoreLabel(score: Double): String {
    val percent = score * 100
    return if (percent < FINE_FROM) "${floor(percent).toInt()}%" else "%.1f%%".format(Locale.getDefault(), minOf(floor(percent * 10) / 10, HIGHEST))
}
