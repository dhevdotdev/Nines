package dev.dhev.nines.data.sync

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlin.time.Duration.Companion.seconds

/**
 * Decides when to read the changes file. Some storage apps answer the first read with the copy they
 * have, fetch the current one because of that read, and never say when it is there.
 */
class ChangesFileChecks(
    private val sync: ChangesFileSync,
    private val store: ChangesFileStore,
) {
    private val checked = Channel<Unit>(Channel.CONFLATED)

    /** Returns after the first look. Whoever collects [lookAgainAfterChecks] takes the later ones. */
    suspend fun check(): SaveResult = sync.sync().also { checked.trySend(Unit) }

    /** Follows up every [check] until cancelled, so run it only while Nines is on screen. */
    suspend fun lookAgainAfterChecks() = checked.receiveAsFlow().collectLatest { lookAgain() }

    suspend fun lookAgain() {
        for (pause in PAUSES) {
            if (store.current() == null) return
            delay(pause)
            sync.sync(lookingAgain = true)
        }
    }

    private companion object {
        val PAUSES = listOf(3.seconds, 7.seconds)
    }
}
