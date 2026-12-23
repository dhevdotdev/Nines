package dev.dhev.nines.data.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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

    suspend fun start(document: String): StartReading = alone {
        val result = try {
            when (codec.decode(documents.read(document, ChangesFileCodec.MAX_BYTES))) {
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
        val previous = store.current()
        if (previous != null && previous.document != document) documents.releaseAccess(previous.document)
        val label = documents.label(document)
        store.set(ChangesFileLink(document = document, name = label.name, storageApp = label.storageApp, held = previous?.held.orEmpty()))
        readAndSave()
        return StartReading.STARTED
    }

    /** Leaves the file and everything already applied as they are. */
    suspend fun stop() = alone {
        val link = store.current() ?: return@alone
        documents.releaseAccess(link.document)
        store.clear()
        habitsFile.save()
    }

    /**
     * Applies new changes, then saves the habits file if anything changed. Safe to call at any time.
     * [lookingAgain] at a file that was only just read doesn't count as another failed read.
     */
    suspend fun sync(lookingAgain: Boolean = false): SaveResult = alone { readAndSave(lookingAgain = lookingAgain) }

    /** The user's answer about the clears that made Nines wait. Other changes apply either way. */
    suspend fun answer(clear: Boolean): SaveResult = alone { readAndSave(clear) }

    private suspend fun <T> alone(block: suspend () -> T): T = withContext(Dispatchers.Default) { mutex.withLock { block() } }

    private suspend fun readAndSave(clear: Boolean? = null, lookingAgain: Boolean = false): SaveResult {
        val link = store.current()
        if (link != null && canReport()) {
            val updated = read(link, clear)
            val ignored = lookingAgain && updated.lastReadFailed
            if (updated != link && !ignored) store.set(updated)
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
            codec.decode(documents.read(link.document, ChangesFileCodec.MAX_BYTES))
        } catch (_: IOException) {
            null
        }
        val listed = (contents as? ChangesFileContents.Readable)?.changes.orEmpty()
        val answered = if (clear == false) keepDays(link, listed) else link
        return when (contents) {
            is ChangesFileContents.Readable -> handle(answered, listed, agreed = clear == true)
            ChangesFileContents.NewerVersion -> answered.copy(problem = ChangesFileProblem.NEWER_VERSION, lastReadFailed = false)
            ChangesFileContents.Unreadable -> answered.afterFailedRead(ChangesFileProblem.NOT_READABLE)
            null -> answered.afterFailedRead(ChangesFileProblem.CANNOT_OPEN)
        }
    }

    private suspend fun keepDays(link: ChangesFileLink, listed: List<Change>): ChangesFileLink {
        applier.decline(link.held, listed)
        return link.copy(held = emptySet(), waiting = emptyList(), clearsWaiting = 0)
    }

    /**
     * Saves first when there is something new, which finds out if the phone was emptied or replaced
     * since the last save. An unreadable habits file can't tell, so the changes wait for the next sync.
     */
    private suspend fun handle(link: ChangesFileLink, listed: List<Change>, agreed: Boolean): ChangesFileLink {
        val new = applier.unhandled(listed)
        if (new.isNotEmpty()) {
            habitsFile.save()
            if (!canReport() || habitsFileStore.current()?.unreadableSince != null) return link
        }
        val settled = link.settle(new, agreed)
        if (settled.waiting.isEmpty()) new.forEach { applier.apply(it) }
        return settled
    }
}

private const val MAX_CLEARS = 10

/** Decides whether [new] changes can apply or have to wait. When the user [agreed], that covers only the clears they were asked about. */
private fun ChangesFileLink.settle(new: List<Change>, agreed: Boolean): ChangesFileLink {
    val clears = new.filter { it.request is ChangeRequest.ClearEntry }.map { it.id }.toSet()
    val unanswered = if (agreed) clears - waiting.toSet() else clears
    val mustAsk = unanswered.size > MAX_CLEARS || unanswered.any { it in held }
    return copy(
        problem = null,
        lastReadFailed = false,
        held = if (mustAsk) held + clears else held - clears,
        waiting = if (mustAsk) new.map { it.id } else emptyList(),
        clearsWaiting = if (mustAsk) clears.size else 0,
    )
}

/** One failed read can be a copy still on its way, so only a second in a row is a problem. */
private fun ChangesFileLink.afterFailedRead(found: ChangesFileProblem) = copy(problem = if (lastReadFailed) found else problem, lastReadFailed = true)

internal val HabitsFileProblem?.pausesChanges: Boolean
    get() = when (this) {
        null, HabitsFileProblem.CANNOT_OPEN, HabitsFileProblem.CANNOT_SAVE -> false
        HabitsFileProblem.OTHER_PHONE, HabitsFileProblem.NEWER_VERSION, HabitsFileProblem.HABITS_GONE -> true
    }
