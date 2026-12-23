package dev.dhev.nines.data.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.local.NinesDatabase
import dev.dhev.nines.data.local.RoomTransactions
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class BackupRepositoryTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-23T08:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 12, 23)
    private lateinit var source: Fixture
    private lateinit var target: Fixture

    private class Fixture(val db: NinesDatabase, clock: Clock) {
        val habits = HabitRepository(db.habitDao(), db.scheduleVersionDao(), db.entryDao(), RoomTransactions(db), clock)
        val backup = BackupRepository(db, db.habitDao(), db.scheduleVersionDao(), db.entryDao(), clock)
    }

    private fun fixture(): Fixture {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NinesDatabase::class.java).allowMainThreadQueries().build()
        return Fixture(db, clock)
    }

    @Before
    fun setUp() {
        source = fixture()
        target = fixture()
    }

    @After
    fun tearDown() {
        source.db.close()
        target.db.close()
    }

    private suspend fun seedSource() {
        val meditate = source.habits.createHabit("Meditate", HabitType.BOOLEAN, color = 1, iconKey = "meditate")
        source.habits.toggleCompletion(meditate, today)
        source.habits.toggleCompletion(meditate, today.minusDays(1))
        val read = source.habits.createHabit(
            "Read",
            HabitType.NUMERICAL,
            color = 2,
            iconKey = "book",
            unit = "pages",
            targetValue = 20.0,
            targetKind = TargetKind.AT_LEAST,
        )
        source.habits.setNumericEntry(read, today, 12.0)
        source.habits.archiveHabit(read)
    }

    @Test
    fun `export then import into an empty database reproduces habits, schedule, entries and archive state`() = runBlocking {
        seedSource()
        val exported = source.backup.export()

        val summary = target.backup.import(BackupCodec.decode(BackupCodec.encode(exported)))

        assertEquals(ImportSummary(habitsAdded = 2, entriesAdded = 3, habitsUntouched = 0), summary)
        assertEquals(exported.habits, target.backup.export().habits)
        assertTrue(target.backup.export().habits.single { it.name == "Read" }.archivedAt != null)
    }

    @Test
    fun `importing the same file twice adds nothing the second time`() = runBlocking {
        seedSource()
        val file = source.backup.export()
        target.backup.import(file)

        val second = target.backup.import(file)

        assertEquals(ImportSummary(habitsAdded = 0, entriesAdded = 0, habitsUntouched = 2), second)
        assertEquals(file.habits, target.backup.export().habits)
    }

    @Test
    fun `import fills missing days but never overwrites a day already logged`() = runBlocking {
        seedSource()
        val file = source.backup.export()
        target.backup.import(file)
        val meditateId = target.db.habitDao().getAll().single { it.name == "Meditate" }.id
        target.habits.clearNumericEntry(meditateId, today.minusDays(1))
        target.habits.setNumericEntry(meditateId, today, 99.0)

        target.backup.import(file)

        val entries = target.db.entryDao().getEntries(meditateId).associateBy { it.date }
        assertEquals(99.0, entries.getValue(today).numericValue!!, 0.0)
        assertTrue(today.minusDays(1) in entries)
    }

    @Test
    fun `decode rejects files that are not Nines exports`() {
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode("not json") }
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode("""{"format":"other","version":1}""") }
        assertThrows(BackupFormatException::class.java) {
            BackupCodec.decode("""{"format":"nines-export","version":99,"exportedAt":"2026-12-23T08:00:00Z","habits":[]}""")
        }
    }
}
