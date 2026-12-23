package dev.dhev.nines.data.sync

import dev.dhev.nines.data.backup.BackupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Saves the habits file while Nines isn't open. */
interface BackgroundSaves {
    fun start()

    fun stop()
}

enum class SaveResult { SAVED, UNCHANGED, NOT_SAVED }

/** What a file the user picked turned out to be. */
sealed interface PickedFile {
    /** Saving here loses nothing. */
    data class Ready(val changes: ChangesReport? = null) : PickedFile

    /** The file holds something this phone doesn't, or has different details, so the user decides. */
    data class HasHabits(val file: HabitsFile, val phoneHasHabits: Boolean) : PickedFile

    data class Refused(val reason: Reason) : PickedFile

    enum class Reason { EXPORT, NOT_NINES, NEWER_VERSION, CANNOT_OPEN }
}

/**
 * Keeps one file the user picked up to date with every Habit. Nines is the only writer, so it never
 * merges: it checks that the file is still its own, and replaces it when a Habit changed.
 * Safe to call from the main thread.
 */
class HabitsFileSync(
    private val backup: BackupRepository,
    private val store: HabitsFileStore,
    private val documents: Documents,
    private val background: BackgroundSaves,
    private val reports: ChangeReports,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    suspend fun inspect(document: String): PickedFile = withContext(Dispatchers.Default) {
        val contents = try {
            HabitsFileCodec.decode(documents.read(document, HabitsFileCodec.MAX_BYTES))
        } catch (_: IOException) {
            return@withContext PickedFile.Refused(PickedFile.Reason.CANNOT_OPEN)
        }
        when (contents) {
            HabitsFileContents.Empty -> PickedFile.Ready()

            HabitsFileContents.Export -> PickedFile.Refused(PickedFile.Reason.EXPORT)

            HabitsFileContents.Unknown -> PickedFile.Refused(PickedFile.Reason.NOT_NINES)

            HabitsFileContents.NewerVersion -> PickedFile.Refused(PickedFile.Reason.NEWER_VERSION)

            is HabitsFileContents.Readable -> {
                val phone = backup.export().habits
                if (contents.file.habits.holdMoreThan(phone)) {
                    PickedFile.HasHabits(contents.file, phoneHasHabits = phone.isNotEmpty())
                } else {
                    PickedFile.Ready(contents.file.changes)
                }
            }
        }
    }

    /** Brings [file] into this phone, then starts saving to it. */
    suspend fun restoreAndStart(document: String, file: HabitsFile): SaveResult {
        backup.restore(file.habits)
        return start(document, file.changes)
    }

    /** Starts saving to [document], replacing what it holds. Changes in [handled] won't apply here again. */
    suspend fun start(document: String, handled: ChangesReport? = null): SaveResult = alone {
        try {
            documents.keepAccess(document, DocumentAccess.READ_AND_WRITE)
        } catch (_: IOException) {
            return@alone SaveResult.NOT_SAVED
        }
        val previous = store.current()?.document
        if (previous != null && previous != document) documents.releaseAccess(previous)
        handled?.let { reports.restore(it) }
        store.set(HabitsFileLink(document = document, writer = UUID.randomUUID().toString(), since = Instant.ofEpochMilli(clock.millis())))
        background.start()
        saveLocked()
    }

    /** Leaves the file and the Habits as they are. */
    suspend fun stop() = alone {
        val link = store.current() ?: return@alone
        background.stop()
        documents.releaseAccess(link.document)
        store.clear()
    }

    suspend fun dismissReplacedEdit() = alone {
        store.current()?.let { store.set(it.copy(replacedAnEdit = false)) }
    }

    /** Saves if a Habit changed since the last save. Safe to call at any time. */
    suspend fun save(): SaveResult = alone { saveLocked() }

    private suspend fun <T> alone(block: suspend () -> T): T = withContext(Dispatchers.Default) { mutex.withLock { block() } }

    private suspend fun saveLocked(): SaveResult {
        val link = store.current()?.takeIf { it.problem != HabitsFileProblem.OTHER_PHONE } ?: return SaveResult.NOT_SAVED
        return try {
            checkAndSave(link)
        } catch (_: FileNotFoundException) {
            note(link, link.copy(problem = HabitsFileProblem.CANNOT_OPEN), SaveResult.NOT_SAVED)
        } catch (_: IOException) {
            note(link, link.copy(problem = HabitsFileProblem.CANNOT_SAVE), SaveResult.NOT_SAVED)
        }
    }

    private suspend fun checkAndSave(link: HabitsFileLink): SaveResult {
        val phone = contents(link)
        val lastSave = link.lastSave ?: return replace(link, phone)
        val found = link.compareWith(documents.read(link.document, HabitsFileCodec.MAX_BYTES), lastSave)
        val readable = link.copy(unreadableSince = null)
        return when (found) {
            FoundFile.OtherPhones -> note(link, readable.copy(problem = HabitsFileProblem.OTHER_PHONE), SaveResult.NOT_SAVED)

            FoundFile.NewerVersion -> note(link, readable.copy(problem = HabitsFileProblem.NEWER_VERSION), SaveResult.NOT_SAVED)

            FoundFile.Unreadable -> {
                val now = clock.instant()
                if (link.isDamaged(now)) replace(link, phone, edited = true) else note(link, link.unreadableAt(now), SaveResult.NOT_SAVED)
            }

            is FoundFile.Ours -> when {
                found.habits.isNotEmpty() && phone.habits.none { it.uuid in found.habits } -> note(link, readable.copy(problem = HabitsFileProblem.HABITS_GONE), SaveResult.NOT_SAVED)
                found.edited -> replace(link, phone, edited = true)
                digestOf(clock.encode(phone.copy(savedAt = lastSave.at))) == lastSave.digest -> note(link, readable.copy(problem = null), SaveResult.UNCHANGED)
                else -> replace(link, phone)
            }
        }
    }

    private suspend fun note(link: HabitsFileLink, updated: HabitsFileLink, result: SaveResult): SaveResult {
        if (updated != link) store.set(updated)
        return result
    }

    /**
     * Writes nothing that a power cut could still take from the phone. [phone] was read before the
     * database reaches the disk, so the file is never ahead of it. Finishes once begun, so the file
     * and the record of it agree.
     */
    private suspend fun replace(link: HabitsFileLink, phone: HabitsFile, edited: Boolean = false): SaveResult = withContext(NonCancellable) {
        if (!backup.reachDisk()) return@withContext SaveResult.NOT_SAVED
        val savedAt = Instant.ofEpochMilli(clock.millis())
        val text = clock.encode(phone.copy(savedAt = savedAt))
        documents.write(link.document, text)
        val label = documents.label(link.document)
        store.set(
            link.copy(
                name = label.name ?: link.name,
                storageApp = label.storageApp ?: link.storageApp,
                lastSave = LastSave(savedAt, digestOf(text)),
                problem = null,
                unreadableSince = null,
                replacedAnEdit = link.replacedAnEdit || edited,
            ),
        )
        SaveResult.SAVED
    }

    /** The report comes first. If a change applies in between, readers see its result before they are told of it. */
    private suspend fun contents(link: HabitsFileLink): HabitsFile {
        val changes = reports.report()
        return HabitsFile(link.writer, clock.instant(), backup.export().habits, changes)
    }
}

private fun Clock.encode(file: HabitsFile): String = HabitsFileCodec.encode(file, LocalDate.now(this), zone)
