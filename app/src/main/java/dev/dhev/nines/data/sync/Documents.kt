package dev.dhev.nines.data.sync

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

data class DocumentLabel(
    val name: String?,
    val storageApp: String?,
)

enum class DocumentAccess { READ, READ_AND_WRITE }

/** Files the user picked in Android's file picker. A file that is gone or off limits throws [FileNotFoundException]. */
interface Documents {
    /** Keeps access to [document] across restarts. */
    suspend fun keepAccess(document: String, access: DocumentAccess)

    suspend fun releaseAccess(document: String)

    /** Stops soon after [maxBytes], so a larger file comes back cut short and doesn't fill the memory. */
    suspend fun read(document: String, maxBytes: Int): String

    suspend fun write(document: String, text: String)

    /** What to call the file on screen, as far as the storage app will say. */
    suspend fun label(document: String): DocumentLabel
}

class PickedDocuments(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : Documents {
    private val resolver: ContentResolver get() = context.contentResolver

    override suspend fun keepAccess(document: String, access: DocumentAccess) = onDocument(document) {
        val flags = when (access) {
            DocumentAccess.READ -> Intent.FLAG_GRANT_READ_URI_PERMISSION
            DocumentAccess.READ_AND_WRITE -> READ_AND_WRITE
        }
        resolver.takePersistableUriPermission(it, flags)
    }

    override suspend fun releaseAccess(document: String) = withContext(io) {
        val uri = Uri.parse(document)
        if (resolver.persistedUriPermissions.any { it.uri == uri }) {
            resolver.releasePersistableUriPermission(uri, READ_AND_WRITE)
        }
    }

    override suspend fun read(document: String, maxBytes: Int): String = onDocument(document) { uri ->
        val input = resolver.openInputStream(uri) ?: throw FileNotFoundException("No input stream")
        input.use { it.readUpTo(maxBytes).toString(Charsets.UTF_8) }
    }

    override suspend fun write(document: String, text: String) = onDocument(document) { uri ->
        val output = resolver.openOutputStream(uri, "wt") ?: throw FileNotFoundException("No output stream")
        output.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    override suspend fun label(document: String): DocumentLabel = try {
        onDocument(document) { DocumentLabel(nameOf(it), storageAppOf(it)) }
    } catch (_: IOException) {
        DocumentLabel(name = null, storageApp = null)
    }

    private fun InputStream.readUpTo(maxBytes: Int): ByteArray {
        val kept = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var count = read(buffer)
        while (count >= 0 && kept.size() < maxBytes) {
            kept.write(buffer, 0, count)
            count = read(buffer)
        }
        return kept.toByteArray()
    }

    private fun nameOf(uri: Uri): String? = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }

    /** Only an app the user can open. Android's own storage has a name nobody would recognize. */
    private fun storageAppOf(uri: Uri): String? {
        val packages = context.packageManager
        val app = uri.authority?.let { packages.resolveContentProvider(it, 0) }?.applicationInfo
        return app?.takeIf { packages.getLaunchIntentForPackage(it.packageName) != null }?.loadLabel(packages)?.toString()
    }

    /** Storage apps run in their own process, and Android passes some of their failures on unchecked. */
    private suspend fun <T> onDocument(document: String, block: (Uri) -> T): T = withContext(io) {
        try {
            block(Uri.parse(document))
        } catch (e: SecurityException) {
            throw FileNotFoundException("No access").apply { initCause(e) }
        } catch (e: IllegalArgumentException) {
            throw FileNotFoundException("No such file").apply { initCause(e) }
        } catch (e: IllegalStateException) {
            throw IOException(e)
        } catch (e: UnsupportedOperationException) {
            throw IOException(e)
        }
    }

    private companion object {
        const val READ_AND_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
