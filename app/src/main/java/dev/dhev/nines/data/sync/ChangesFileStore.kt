package dev.dhev.nines.data.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

enum class ChangesFileProblem { CANNOT_OPEN, NOT_READABLE, NEWER_VERSION }

/** The changes file in use and how the last read of it went. */
data class ChangesFileLink(
    val document: String,
    val name: String? = null,
    val storageApp: String? = null,
    val problem: ChangesFileProblem? = null,
    /** The last read made no sense. One such read can be a copy still being written. */
    val unreadable: Boolean = false,
    /** Ids of the changes held back until the user agrees to clear [clearsWaiting] Entries. */
    val waiting: List<String> = emptyList(),
    val clearsWaiting: Int = 0,
)

class ChangesFileStore(
    private val preferences: DataStore<Preferences>,
) {
    val link: Flow<ChangesFileLink?> = preferences.data.map(::read)

    suspend fun current(): ChangesFileLink? = link.first()

    suspend fun set(link: ChangesFileLink) {
        preferences.edit { stored ->
            stored.clear()
            stored[documentKey] = link.document
            link.name?.let { stored[nameKey] = it }
            link.storageApp?.let { stored[storageAppKey] = it }
            link.problem?.let { stored[problemKey] = it.name }
            stored[unreadableKey] = link.unreadable
            stored[waitingKey] = JSONArray(link.waiting).toString()
            stored[clearsWaitingKey] = link.clearsWaiting
        }
    }

    suspend fun clear() {
        preferences.edit { it.clear() }
    }

    private fun read(stored: Preferences): ChangesFileLink? = stored[documentKey]?.let { document ->
        val waiting = JSONArray(stored[waitingKey] ?: "[]")
        ChangesFileLink(
            document = document,
            name = stored[nameKey],
            storageApp = stored[storageAppKey],
            problem = stored[problemKey]?.let { name -> ChangesFileProblem.entries.find { it.name == name } },
            unreadable = stored[unreadableKey] ?: false,
            waiting = List(waiting.length()) { waiting.getString(it) },
            clearsWaiting = stored[clearsWaitingKey] ?: 0,
        )
    }

    private companion object {
        val documentKey = stringPreferencesKey("document")
        val nameKey = stringPreferencesKey("name")
        val storageAppKey = stringPreferencesKey("storage_app")
        val problemKey = stringPreferencesKey("problem")
        val unreadableKey = booleanPreferencesKey("unreadable")
        val waitingKey = stringPreferencesKey("waiting")
        val clearsWaitingKey = intPreferencesKey("clears_waiting")
    }
}

private val Context.changesFilePreferences by preferencesDataStore(name = "nines_changes_file")

fun Context.changesFileStore(): ChangesFileStore = ChangesFileStore(changesFilePreferences)
