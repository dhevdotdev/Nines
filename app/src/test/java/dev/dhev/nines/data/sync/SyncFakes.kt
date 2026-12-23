package dev.dhev.nines.data.sync

import java.io.FileNotFoundException
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

internal class FakeDocuments : Documents {
    val files = mutableMapOf<String, String>()
    val held = mutableSetOf<String>()
    var writes = 0
    var readOnly = false
    var saving = true
    var labelled = true

    /** Runs just before the next write lands. */
    var beforeWrite: (suspend () -> Unit)? = null

    override suspend fun keepAccess(document: String, access: DocumentAccess) {
        if (readOnly && access == DocumentAccess.READ_AND_WRITE) throw FileNotFoundException("read only")
        held += document
    }

    override suspend fun releaseAccess(document: String) {
        held -= document
    }

    override suspend fun read(document: String, maxBytes: Int): String = files[document]?.take(maxBytes) ?: throw FileNotFoundException(document)

    override suspend fun write(document: String, text: String) {
        beforeWrite?.also { beforeWrite = null }?.invoke()
        if (!saving) throw IOException("storage full")
        files[document] = text
        writes++
    }

    override suspend fun label(document: String): DocumentLabel {
        val label = DocumentLabel(name = "$document.json", storageApp = "Files")
        return if (labelled) label else DocumentLabel(name = null, storageApp = null)
    }
}

internal class RecordingBackground : BackgroundSaves {
    var running = false

    override fun start() {
        running = true
    }

    override fun stop() {
        running = false
    }
}

internal class SteppingClock(private var now: Instant) : Clock() {
    fun advance(by: Duration) {
        now = now.plus(by)
    }

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now
}
