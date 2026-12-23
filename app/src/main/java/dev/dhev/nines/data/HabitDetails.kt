package dev.dhev.nines.data

import dev.dhev.nines.data.local.entity.TargetKind

/** Everything about a Habit that can be edited. */
data class HabitDetails(
    val name: String,
    val color: Int,
    val iconKey: String,
    val backgroundStyleKey: String? = null,
    val unit: String? = null,
    val frequency: Frequency = Frequency(1, 1),
    val target: Target = Target(null, null),
) {
    data class Frequency(val numerator: Int, val denominator: Int)

    data class Target(val value: Double?, val kind: TargetKind?)
}

/** An edit in progress. The Habit may have changed since [before] was read. */
data class HabitEdit(
    val before: HabitDetails,
    val after: HabitDetails,
) {
    /** [now] with only the fields that this edit changed. */
    fun onto(now: HabitDetails) = HabitDetails(
        name = pick(now) { name },
        color = pick(now) { color },
        iconKey = pick(now) { iconKey },
        backgroundStyleKey = pick(now) { backgroundStyleKey },
        unit = pick(now) { unit },
        frequency = pick(now) { frequency },
        target = pick(now) { target },
    )

    private fun <T> pick(now: HabitDetails, field: HabitDetails.() -> T): T = if (after.field() == before.field()) now.field() else after.field()
}
