package dev.dhev.nines.data.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant

/** What stops the habits file from being saved. */
enum class HabitsFileProblem {
    CANNOT_OPEN,
    CANNOT_SAVE,
    OTHER_PHONE,
    NEWER_VERSION,
    HABITS_GONE,
}

data class LastSave(
    val at: Instant,
    val digest: String,
)

/** The habits file in use and how the last check of it went. */
data class HabitsFileLink(
    val document: String,
    val writer: String,
    val since: Instant,
    val name: String? = null,
    val storageApp: String? = null,
    val lastSave: LastSave? = null,
    val problem: HabitsFileProblem? = null,
    /** When reads began to make no sense, until one does. Such a read can be a copy still being written. */
    val unreadableSince: Instant? = null,
    val replacedAnEdit: Boolean = false,
)

class HabitsFileStore(
    private val preferences: DataStore<Preferences>,
) {
    val link: Flow<HabitsFileLink?> = preferences.data.map(::read)

    suspend fun current(): HabitsFileLink? = link.first()

    suspend fun set(link: HabitsFileLink) {
        preferences.edit { stored ->
            stored.clear()
            stored[documentKey] = link.document
            stored[writerKey] = link.writer
            stored[sinceKey] = link.since.toEpochMilli()
            link.name?.let { stored[nameKey] = it }
            link.storageApp?.let { stored[storageAppKey] = it }
            link.lastSave?.let {
                stored[savedAtKey] = it.at.toEpochMilli()
                stored[digestKey] = it.digest
            }
            link.problem?.let { stored[problemKey] = it.name }
            link.unreadableSince?.let { stored[unreadableSinceKey] = it.toEpochMilli() }
            stored[replacedAnEditKey] = link.replacedAnEdit
        }
    }

    suspend fun clear() {
        preferences.edit { it.clear() }
    }

    private fun read(stored: Preferences): HabitsFileLink? = stored[documentKey]?.let { document ->
        val savedAt = stored[savedAtKey]
        val digest = stored[digestKey]
        HabitsFileLink(
            document = document,
            writer = stored[writerKey].orEmpty(),
            since = Instant.ofEpochMilli(stored[sinceKey] ?: 0L),
            name = stored[nameKey],
            storageApp = stored[storageAppKey],
            lastSave = if (savedAt != null && digest != null) LastSave(Instant.ofEpochMilli(savedAt), digest) else null,
            problem = stored[problemKey]?.let { name -> HabitsFileProblem.entries.find { it.name == name } },
            unreadableSince = stored[unreadableSinceKey]?.let(Instant::ofEpochMilli),
            replacedAnEdit = stored[replacedAnEditKey] ?: false,
        )
    }

    private companion object {
        val documentKey = stringPreferencesKey("document")
        val writerKey = stringPreferencesKey("writer")
        val sinceKey = longPreferencesKey("since")
        val nameKey = stringPreferencesKey("name")
        val storageAppKey = stringPreferencesKey("storage_app")
        val savedAtKey = longPreferencesKey("saved_at")
        val digestKey = stringPreferencesKey("digest")
        val problemKey = stringPreferencesKey("problem")
        val unreadableSinceKey = longPreferencesKey("unreadable_since")
        val replacedAnEditKey = booleanPreferencesKey("replaced_an_edit")
    }
}

private val Context.habitsFilePreferences by preferencesDataStore(name = "nines_habits_file")

fun Context.habitsFileStore(): HabitsFileStore = HabitsFileStore(habitsFilePreferences)
