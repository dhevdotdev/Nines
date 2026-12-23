package dev.dhev.nines.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.dhev.nines.data.local.NinesDatabase
import dev.dhev.nines.data.local.RoomTransactions
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.ReminderEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DeleteArchivedHabitTest {
    private lateinit var db: NinesDatabase
    private lateinit var habits: HabitRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NinesDatabase::class.java).allowMainThreadQueries().build()
        habits = HabitRepository(db.habitDao(), db.scheduleVersionDao(), db.entryDao(), RoomTransactions(db))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun habit(name: String): Long = habits.createHabit(name, HabitType.BOOLEAN, color = 1, iconKey = "run").also {
        habits.toggleCompletion(it, LocalDate.now())
        db.reminderDao().upsert(ReminderEntity(it, LocalTime.NOON))
    }

    @Test
    fun `deleting an archived habit removes everything it owned and nothing else`() = runBlocking {
        val gone = habit("Gone")
        val kept = habit("Kept")
        habits.archiveHabit(gone)

        habits.deleteArchivedHabit(gone)

        assertEquals(listOf(kept), db.habitDao().getAll().map { it.id })
        assertEquals(0, db.entryDao().getEntries(gone).size + db.scheduleVersionDao().getVersions(gone).size)
        assertEquals(listOf(kept), db.reminderDao().all().map { it.habitId })
        assertEquals(1, db.entryDao().getEntries(kept).size)
    }

    @Test
    fun `an active habit cannot be deleted`() = runBlocking {
        val active = habit("Active")

        habits.deleteArchivedHabit(active)

        assertEquals(1, db.habitDao().getAll().size)
    }
}
