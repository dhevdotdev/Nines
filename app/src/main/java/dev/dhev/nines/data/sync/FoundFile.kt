package dev.dhev.nines.data.sync

import java.security.MessageDigest
import java.time.Duration
import java.time.Instant

/** How the file compares with what this phone last saved to it. */
internal sealed interface FoundFile {
    /** Safe to replace. [habits] are the uuids in it. [edited] when something other than Nines changed the last save. */
    data class Ours(val habits: Set<String>, val edited: Boolean) : FoundFile

    data object OtherPhones : FoundFile

    data object NewerVersion : FoundFile

    data object Unreadable : FoundFile
}

internal fun HabitsFileLink.compareWith(text: String, lastSave: LastSave): FoundFile = when (val contents = HabitsFileCodec.decode(text)) {
    HabitsFileContents.NewerVersion -> FoundFile.NewerVersion
    is HabitsFileContents.Readable -> compareWith(contents.file, text, lastSave)
    HabitsFileContents.Empty, HabitsFileContents.Export, HabitsFileContents.Unknown -> FoundFile.Unreadable
}

/** A storage app may still show an older copy, from an earlier save or from before this phone used the file. */
private fun HabitsFileLink.compareWith(file: HabitsFile, text: String, lastSave: LastSave): FoundFile {
    val savedHere = file.writer == writer
    return if (!savedHere && file.savedAt.isAfter(since)) {
        FoundFile.OtherPhones
    } else {
        FoundFile.Ours(
            habits = file.habits.mapTo(mutableSetOf()) { it.uuid },
            edited = savedHere && file.savedAt == lastSave.at && digestOf(text) != lastSave.digest,
        )
    }
}

private val TIME_TO_FINISH_WRITING = Duration.ofMinutes(1)

/** A copy still being written can be read again at any moment, so only time tells it from a damaged file. */
internal fun HabitsFileLink.isDamaged(now: Instant): Boolean = unreadableSince != null && Duration.between(unreadableSince, now) >= TIME_TO_FINISH_WRITING

/** Counts from [now] if the clock was set back, or the wait could last as long as the clock moved. */
internal fun HabitsFileLink.unreadableAt(now: Instant): HabitsFileLink = copy(unreadableSince = unreadableSince?.takeIf { it <= now } ?: now)

internal fun digestOf(text: String): String = MessageDigest.getInstance("SHA-256")
    .digest(text.toByteArray(Charsets.UTF_8))
    .joinToString("") { "%02x".format(it) }
