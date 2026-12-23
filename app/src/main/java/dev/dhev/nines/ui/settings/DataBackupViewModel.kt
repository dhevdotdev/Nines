package dev.dhev.nines.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.dhev.nines.data.backup.BackupCodec
import dev.dhev.nines.data.backup.BackupFormatException
import dev.dhev.nines.data.backup.BackupRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Runs export and import against a document the user picked, and reports the outcome in one line. */
class DataBackupViewModel(
    private val backup: BackupRepository,
    private val contentResolver: ContentResolver,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun messageShown() {
        _message.value = null
    }

    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            _message.value = try {
                val text = BackupCodec.encode(backup.export())
                withContext(io) {
                    val out = contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No output stream")
                    out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
                "Exported your habits"
            } catch (e: IOException) {
                "Could not write the file: ${e.message ?: "unknown error"}"
            }
        }
    }

    fun importFrom(uri: Uri) {
        viewModelScope.launch {
            _message.value = try {
                val text = withContext(io) {
                    val input = contentResolver.openInputStream(uri) ?: throw IOException("No input stream")
                    input.use { it.readBytes().toString(Charsets.UTF_8) }
                }
                val summary = backup.import(BackupCodec.decode(text))
                importMessage(summary.habitsAdded, summary.entriesAdded)
            } catch (e: BackupFormatException) {
                e.message ?: "That file could not be imported"
            } catch (e: IOException) {
                "Could not read the file: ${e.message ?: "unknown error"}"
            }
        }
    }

    private fun importMessage(habits: Int, entries: Int): String = when {
        habits == 0 && entries == 0 -> "Nothing new to import"
        else -> "Added ${plural(habits, "habit")} and ${plural(entries, "day")} of history"
    }

    private fun plural(count: Int, noun: String) = if (count == 1) "1 $noun" else "$count ${noun}s"
}
