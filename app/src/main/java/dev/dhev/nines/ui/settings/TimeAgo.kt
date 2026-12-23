package dev.dhev.nines.ui.settings

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.Duration
import java.time.Instant

private const val MINUTE_MS = 60_000L

internal fun Clock.everyMinute(): Flow<Instant> = flow {
    while (true) {
        emit(instant())
        delay(MINUTE_MS)
    }
}

/** Screens tick once a minute, so [at] can be a little later than [now]. */
internal fun timeAgo(at: Instant, now: Instant): String {
    val age = Duration.between(at, now)
    return when {
        age.toMinutes() < 1 -> "just now"
        age.toHours() < 1 -> "${count(age.toMinutes(), "minute")} ago"
        age.toDays() < 1 -> "${count(age.toHours(), "hour")} ago"
        else -> "${count(age.toDays(), "day")} ago"
    }
}

internal fun count(amount: Long, noun: String) = if (amount == 1L) "1 $noun" else "$amount ${noun}s"
