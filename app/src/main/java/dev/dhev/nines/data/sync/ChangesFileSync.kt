package dev.dhev.nines.data.sync

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

enum class StartReading { STARTED, NOT_CHANGES, NEWER_VERSION, CANNOT_OPEN }

/**
 * Reads the changes file the user picked and applies what is new in it, then saves the habits file,
 * which reports the results. Nines never writes the changes file.
 */
class ChangesFileSync(
    private val codec: ChangesFileCodec,
    private val applier: ChangeApplier,
    private val store: ChangesFileStore,
    private val documents: Documents,
    private val habitsFileStore: HabitsFileStore,
    private val habitsFile: HabitsFileSync,
) {
    private val mutex = Mutex()

    suspend fun start(document: String): StartReading = mutex.withLock {
        val result = try {
            when (codec.decode(documents.read(document))) {
                is ChangesFileContents.Readable -> StartReading.STARTED
                ChangesFileContents.NewerVersion -> StartReading.NEWER_VERSION
                ChangesFileContents.Unreadable -> StartReading.NOT_CHANGES
            }
        } catch (_: IOException) {
            StartReading.CANNOT_OPEN
        }
        if (result == StartReading.STARTED) use(document) else result
    }

    private suspend fun use(document: String): StartReading {
        try {
            documents.keepAccess(document, DocumentAccess.READ)
        } catch (_: IOException) {
            return StartReading.CANNOT_OPEN
        }
        val previous = store.current()?.document
        if (previous != null && previous != document) documents.releaseAccess(previous)
        val label = documents.label(document)
        store.set(ChangesFileLink(document = document, name = label.name, storageApp = label.storageApp))
        readAndSave()
        return StartReading.STARTED
    }

    /** Leaves the file and everything already applied as they are. */
    suspend fun stop() = mutex.withLock {
        val link = store.current() ?: return@withLock
        documents.releaseAccess(link.document)
        store.clear()
        applier.unhandled(emptyList())
        habitsFile.save()
    }

    /** Applies new changes, then saves the habits file if anything changed. Safe to call at any time. */
    suspend fun sync(): SaveResult = mutex.withLock { readAndSave() }

    /** The user's answer about clearing the Entries that made Nines wait. Other changes apply either way. */
    suspend fun answer(clear: Boolean): SaveResult = mutex.withLock { readAndSave(clear) }

    private suspend fun readAndSave(clear: Boolean? = null): SaveResult {
        val link = store.current()
        if (link != null && canReport()) {
            val updated = read(link, clear)
            if (updated != link) store.set(updated)
        }
        return habitsFile.save()
    }

    /** Without a habits file of its own, a phone could neither report the results nor know if another phone took over. */
    private suspend fun canReport(): Boolean {
        val file = habitsFileStore.current()
        return file != null && !file.problem.pausesChanges
    }

    private suspend fun read(link: ChangesFileLink, clear: Boolean?): ChangesFileLink {
        val contents = try {
            codec.decode(documents.read(link.document))
        } catch (_: IOException) {
            return link.afterFailedRead(ChangesFileProblem.CANNOT_OPEN)
        }
        return when (contents) {
            is ChangesFileContents.Readable -> handle(link, contents.changes, clear)
            ChangesFileContents.NewerVersion -> link.copy(problem = ChangesFileProblem.NEWER_VERSION, lastReadFailed = false)
            ChangesFileContents.Unreadable -> link.afterFailedRead(ChangesFileProblem.NOT_READABLE)
        }
    }

    private suspend fun handle(link: ChangesFileLink, listed: List<Change>, clear: Boolean?): ChangesFileLink {
        val new = applier.unhandled(listed)
        val clears = new.filter { it.request is ChangeRequest.ClearEntry }
        val (answered, unanswered) = clears.partition { clear != null && it.id in link.waiting }
        val readable = link.copy(problem = null, lastReadFailed = false, waiting = emptyList(), clearsWaiting = 0)
        if (unanswered.size > MAX_CLEARS) return readable.copy(waiting = new.map { it.id }, clearsWaiting = clears.size)
        val declined = if (clear == false) answered else emptyList()
        applier.decline(declined)
        (new - declined.toSet()).forEach { applier.apply(it) }
        return readable
    }

    private companion object {
        const val MAX_CLEARS = 10
    }
}

/** One failed read can be a copy still on its way, so only a second in a row is a problem. */
private fun ChangesFileLink.afterFailedRead(found: ChangesFileProblem) = copy(problem = if (lastReadFailed) found else problem, lastReadFailed = true)

internal val HabitsFileProblem?.pausesChanges: Boolean
    get() = when (this) {
        null, HabitsFileProblem.CANNOT_OPEN, HabitsFileProblem.CANNOT_SAVE -> false
        HabitsFileProblem.OTHER_PHONE, HabitsFileProblem.NEWER_VERSION, HabitsFileProblem.HABITS_GONE -> true
    }
