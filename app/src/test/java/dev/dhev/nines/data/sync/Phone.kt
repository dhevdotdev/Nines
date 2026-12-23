package dev.dhev.nines.data.sync

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.backup.BackupRepository
import dev.dhev.nines.data.local.NinesDatabase
import dev.dhev.nines.data.local.entity.HabitType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.File
import java.time.Clock

/** One phone running Nines. Two of them can share [documents]. */
internal class Phone(folder: File, val documents: FakeDocuments, clock: Clock) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val databaseFile = File(folder, "nines.db")
    val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(), NinesDatabase::class.java, databaseFile.path)
        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .allowMainThreadQueries()
        .build()
    val habits = HabitRepository(db.habitDao(), db.scheduleVersionDao(), db.entryDao(), clock)
    val backup = BackupRepository(db, db.habitDao(), db.scheduleVersionDao(), db.entryDao(), clock)
    val store = HabitsFileStore(PreferenceDataStoreFactory.create(scope = scope) { File(folder, "link.preferences_pb") })
    val background = RecordingBackground()
    val sync = HabitsFileSync(backup, store, documents, background, clock)

    suspend fun addHabit(name: String): Long = habits.createHabit(name, HabitType.BOOLEAN, color = 1, iconKey = "book")

    suspend fun names(): List<String> = backup.export().habits.map { it.name }

    suspend fun link(): HabitsFileLink = checkNotNull(store.current())

    fun close() {
        db.close()
        scope.cancel()
    }
}
