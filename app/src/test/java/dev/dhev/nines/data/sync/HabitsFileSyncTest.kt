package dev.dhev.nines.data.sync

import android.app.Application
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import dev.dhev.nines.data.HabitDetails
import dev.dhev.nines.data.backup.BackupCodec
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class HabitsFileSyncTest {
    @get:Rule val folder = TemporaryFolder()

    private val clock = SteppingClock(Instant.parse("2026-12-23T08:00:00Z"))
    private val today = LocalDate.of(2026, 12, 23)
    private val documents = FakeDocuments()
    private lateinit var phone: Phone
    private lateinit var other: Phone

    @Before
    fun setUp() {
        phone = Phone(folder.newFolder(), documents, clock)
        other = Phone(folder.newFolder(), documents, clock)
    }

    @After
    fun tearDown() {
        phone.close()
        other.close()
    }

    private fun saved(): HabitsFile = (HabitsFileCodec.decode(documents.files.getValue(FILE)) as HabitsFileContents.Readable).file

    private suspend fun startWith(vararg names: String) {
        names.forEach { phone.addHabit(it) }
        assertEquals(SaveResult.SAVED, phone.sync.start(FILE))
        clock.advance(Duration.ofMinutes(1))
    }

    @Test
    fun `starting saves every habit, keeps access and turns on background saves`() = runBlocking {
        startWith("Read", "Run")

        assertEquals(listOf("Read", "Run"), saved().habits.map { it.name })
        assertTrue(FILE in documents.held)
        assertTrue(phone.background.running)
        assertEquals("$FILE.json", phone.link().name)
        assertEquals("Files", phone.link().storageApp)
    }

    @Test
    fun `nothing is saved before a file is chosen`() = runBlocking {
        phone.addHabit("Read")

        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertEquals(0, documents.writes)
    }

    @Test
    fun `an unchanged phone writes nothing`() = runBlocking {
        startWith("Read")

        assertEquals(SaveResult.UNCHANGED, phone.sync.save())
        assertEquals(1, documents.writes)
    }

    @Test
    fun `a new entry is saved`() = runBlocking {
        startWith("Read")
        phone.habits.toggleCompletion(phone.db.habitDao().getAll().single().id, today)

        assertEquals(SaveResult.SAVED, phone.sync.save())
        assertEquals(listOf(today), saved().habits.single().entries.map { it.date })
    }

    @Test
    fun `a new day is saved because scores move`() = runBlocking {
        startWith("Read")
        clock.advance(Duration.ofDays(1))

        assertEquals(SaveResult.SAVED, phone.sync.save())
        assertEquals("2026-12-24", JSONObject(documents.files.getValue(FILE)).getString("scoresFor"))
    }

    @Test
    fun `a change made during a save is saved by the next one`() = runBlocking {
        startWith("Read")
        phone.addHabit("Run")
        documents.beforeWrite = { phone.addHabit("Swim") }
        phone.sync.save()
        assertEquals(listOf("Read", "Run"), saved().habits.map { it.name })

        assertEquals(SaveResult.SAVED, phone.sync.save())
        assertEquals(listOf("Read", "Run", "Swim"), saved().habits.map { it.name })
    }

    @Test
    fun `nothing is written while the database can't reach the disk`() = runBlocking {
        startWith("Read")
        val before = documents.files.getValue(FILE)
        SQLiteDatabase.openDatabase(phone.databaseFile.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING).use { reader ->
            reader.beginTransactionReadOnly()
            DatabaseUtils.queryNumEntries(reader, "habits")
            phone.addHabit("Run")

            assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
            assertEquals(before, documents.files.getValue(FILE))
            assertNull(phone.link().problem)
            reader.endTransaction()
        }

        assertEquals(SaveResult.SAVED, phone.sync.save())
        assertEquals(listOf("Read", "Run"), saved().habits.map { it.name })
    }

    @Test
    fun `a missing file is reported, and saving resumes when it comes back`() = runBlocking {
        startWith("Read")
        val text = documents.files.remove(FILE)!!
        phone.addHabit("Run")

        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertEquals(HabitsFileProblem.CANNOT_OPEN, phone.link().problem)
        assertEquals(listOf("Read", "Run"), phone.names())

        documents.files[FILE] = text
        assertEquals(SaveResult.SAVED, phone.sync.save())
        assertNull(phone.link().problem)
    }

    @Test
    fun `a failed save is reported and tried again`() = runBlocking {
        startWith("Read")
        phone.addHabit("Run")
        documents.saving = false
        phone.sync.save()
        assertEquals(HabitsFileProblem.CANNOT_SAVE, phone.link().problem)

        documents.saving = true
        assertEquals(SaveResult.SAVED, phone.sync.save())
        assertNull(phone.link().problem)
    }

    @Test
    fun `a failed first save is tried again`() = runBlocking {
        phone.addHabit("Read")
        documents.saving = false
        assertEquals(SaveResult.NOT_SAVED, phone.sync.start(FILE))

        documents.saving = true
        assertEquals(SaveResult.SAVED, phone.sync.save())
        assertEquals(listOf("Read"), saved().habits.map { it.name })
    }

    @Test
    fun `a save counts even when the storage app cannot name the file`() = runBlocking {
        documents.labelled = false
        startWith("Read")

        assertNull(phone.link().problem)
        assertEquals(SaveResult.UNCHANGED, phone.sync.save())
    }

    @Test
    fun `an unreadable file is left alone at first`() = runBlocking {
        startWith("Read")
        val good = documents.files.getValue(FILE)
        documents.files[FILE] = good.take(40)

        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertNull(phone.link().problem)
        assertEquals(1, documents.writes)

        documents.files[FILE] = good
        assertEquals(SaveResult.UNCHANGED, phone.sync.save())
        assertNull(phone.link().unreadableSince)
        assertFalse(phone.link().replacedAnEdit)
    }

    @Test
    fun `a file that stays unreadable for a minute is replaced`() = runBlocking {
        startWith("Read")
        documents.files[FILE] = "{ broken"
        phone.sync.save()
        clock.advance(Duration.ofSeconds(59))
        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertEquals("{ broken", documents.files.getValue(FILE))
        clock.advance(Duration.ofSeconds(1))

        assertEquals(SaveResult.SAVED, phone.sync.save())
        assertEquals(listOf("Read"), saved().habits.map { it.name })
        assertTrue(phone.link().replacedAnEdit)
    }

    @Test
    fun `setting the clock back starts the minute again`() = runBlocking {
        startWith("Read")
        documents.files[FILE] = "{ broken"
        phone.sync.save()
        clock.advance(Duration.ofDays(-1))
        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        clock.advance(Duration.ofMinutes(1))

        assertEquals(SaveResult.SAVED, phone.sync.save())
    }

    @Test
    fun `any readable copy starts the minute again`() = runBlocking {
        startWith("Read")
        val newer = documents.files.getValue(FILE).replace("\"version\": 1", "\"version\": 2")
        documents.files[FILE] = "{ broken"
        phone.sync.save()
        clock.advance(Duration.ofHours(1))
        documents.files[FILE] = newer
        phone.sync.save()
        documents.files[FILE] = newer.dropLast(5)

        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertEquals(newer.dropLast(5), documents.files.getValue(FILE))
    }

    @Test
    fun `the end of a longer copy left behind is not an edit`() = runBlocking {
        startWith("Read")
        val good = documents.files.getValue(FILE)
        documents.files[FILE] = good + good.takeLast(200)

        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        documents.files[FILE] = good
        assertEquals(SaveResult.UNCHANGED, phone.sync.save())
        assertFalse(phone.link().replacedAnEdit)
    }

    @Test
    fun `an edit made in the file is replaced and reported until dismissed`() = runBlocking {
        startWith("Read")
        documents.files[FILE] = documents.files.getValue(FILE).replace("Read", "Sleep")

        assertEquals(SaveResult.SAVED, phone.sync.save())
        assertEquals(listOf("Read"), saved().habits.map { it.name })
        assertEquals(listOf("Read"), phone.names())
        assertTrue(phone.link().replacedAnEdit)

        phone.sync.dismissReplacedEdit()
        assertFalse(phone.link().replacedAnEdit)
    }

    @Test
    fun `an older copy of the file is not mistaken for an edit`() = runBlocking {
        startWith("Read")
        val older = documents.files.getValue(FILE)
        phone.addHabit("Run")
        phone.sync.save()
        documents.files[FILE] = older

        assertEquals(SaveResult.UNCHANGED, phone.sync.save())
        assertFalse(phone.link().replacedAnEdit)
        assertNull(phone.link().problem)
    }

    @Test
    fun `when another phone takes over, this one stops for good`() = runBlocking {
        startWith("Read")
        other.addHabit("Run")
        other.sync.start(FILE)
        clock.advance(Duration.ofMinutes(1))
        phone.addHabit("Swim")

        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertEquals(HabitsFileProblem.OTHER_PHONE, phone.link().problem)
        assertEquals(listOf("Run"), saved().habits.map { it.name })
        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertEquals(SaveResult.UNCHANGED, other.sync.save())
    }

    @Test
    fun `picking the file again after a takeover ignores copies from before it`() = runBlocking {
        startWith("Read")
        other.sync.start(FILE)
        val othersCopy = documents.files.getValue(FILE)
        clock.advance(Duration.ofMinutes(1))
        phone.sync.start(FILE)
        documents.files[FILE] = othersCopy

        phone.sync.save()

        assertNull(phone.link().problem)
    }

    @Test
    fun `a file saved by a newer version is left alone`() = runBlocking {
        startWith("Read")
        val newer = documents.files.getValue(FILE).replace("\"version\": 1", "\"version\": 2")
        documents.files[FILE] = newer
        phone.addHabit("Run")

        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertEquals(HabitsFileProblem.NEWER_VERSION, phone.link().problem)
        assertEquals(newer, documents.files.getValue(FILE))
    }

    @Test
    fun `an emptied phone never replaces a file that holds habits`() = runBlocking {
        startWith("Read")
        phone.db.clearAllTables()

        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertEquals(HabitsFileProblem.HABITS_GONE, phone.link().problem)
        assertEquals(listOf("Read"), saved().habits.map { it.name })
    }

    @Test
    fun `a phone that lost its habits and started new ones never replaces them`() = runBlocking {
        startWith("Read")
        phone.db.clearAllTables()
        phone.addHabit("Run")

        assertEquals(SaveResult.NOT_SAVED, phone.sync.save())
        assertEquals(HabitsFileProblem.HABITS_GONE, phone.link().problem)
        assertEquals(listOf("Read"), saved().habits.map { it.name })

        phone.sync.restoreAndStart(FILE, saved())
        assertNull(phone.link().problem)
        assertEquals(listOf("Run", "Read"), saved().habits.map { it.name })
    }

    @Test
    fun `stopping keeps the file and the habits, and gives up access`() = runBlocking {
        startWith("Read")
        phone.sync.stop()
        phone.addHabit("Run")
        phone.sync.save()

        assertNull(phone.store.current())
        assertFalse(phone.background.running)
        assertTrue(documents.held.isEmpty())
        assertEquals(listOf("Read"), saved().habits.map { it.name })
        assertEquals(listOf("Read", "Run"), phone.names())
    }

    @Test
    fun `choosing another file gives up the first`() = runBlocking {
        startWith("Read")
        phone.sync.start("second")

        assertEquals(setOf("second"), documents.held)
        assertEquals("second", phone.link().document)
    }

    @Test
    fun `a file that cannot be written is not taken`() = runBlocking {
        documents.readOnly = true

        assertEquals(SaveResult.NOT_SAVED, phone.sync.start(FILE))
        assertNull(phone.store.current())
    }

    @Test
    fun `picking an empty file needs no question`() = runBlocking {
        documents.files[FILE] = ""

        assertEquals(PickedFile.Ready(), phone.sync.inspect(FILE))
    }

    @Test
    fun `picking a file this phone already covers needs no question`() = runBlocking {
        startWith("Read")
        phone.addHabit("Run")

        assertEquals(PickedFile.Ready(), phone.sync.inspect(FILE))
    }

    @Test
    fun `picking a file with other habits asks first`() = runBlocking {
        startWith("Read")

        assertEquals(PickedFile.HasHabits(saved(), phoneHasHabits = false), other.sync.inspect(FILE))
        other.addHabit("Run")
        assertEquals(PickedFile.HasHabits(saved(), phoneHasHabits = true), other.sync.inspect(FILE))
    }

    @Test
    fun `picking a file with a later entry asks first`() = runBlocking {
        startWith("Read")
        other.backup.import(phone.backup.export())
        val habit = phone.db.habitDao().getAll().single().id
        phone.habits.setNumericEntry(habit, today, 5.0)
        other.backup.import(phone.backup.export())
        assertEquals(PickedFile.Ready(), other.sync.inspect(FILE))
        clock.advance(Duration.ofMinutes(1))
        phone.habits.setNumericEntry(habit, today, 9.0)
        phone.sync.save()

        assertTrue(other.sync.inspect(FILE) is PickedFile.HasHabits)
    }

    @Test
    fun `picking a file with different details asks first`() = runBlocking {
        startWith("Read")
        val habit = phone.db.habitDao().getAll().single()
        val before = phone.backup.export()
        suspend fun asksAfter(change: suspend () -> Unit): Boolean {
            other.db.clearAllTables()
            phone.backup.restore(before.habits)
            other.backup.import(before)
            change()
            phone.sync.save()
            return other.sync.inspect(FILE) is PickedFile.HasHabits
        }

        assertFalse(asksAfter {})
        assertTrue(asksAfter { phone.db.habitDao().update(habit.copy(name = "Read books")) })
        assertTrue(asksAfter { phone.db.habitDao().update(habit.copy(color = 2)) })
        assertTrue(asksAfter { phone.habits.archiveHabit(habit.id) })
        assertTrue(asksAfter { phone.habits.updateHabit(habit.id) { it.copy(frequency = HabitDetails.Frequency(3, 7)) } })
    }

    @Test
    fun `files Nines did not make are refused and left alone`() = runBlocking {
        suspend fun refusal(text: String): PickedFile {
            documents.files[FILE] = text
            return phone.sync.inspect(FILE)
        }
        assertEquals(PickedFile.Refused(PickedFile.Reason.NOT_NINES), refusal("my notes"))
        assertEquals(PickedFile.Refused(PickedFile.Reason.NOT_NINES), refusal("""{"format":"other"}"""))
        assertEquals(PickedFile.Refused(PickedFile.Reason.EXPORT), refusal(BackupCodec.encode(phone.backup.export())))
        assertEquals(PickedFile.Refused(PickedFile.Reason.NEWER_VERSION), refusal("""{"format":"nines-habits","version":2}"""))
        documents.files.clear()
        assertEquals(PickedFile.Refused(PickedFile.Reason.CANNOT_OPEN), phone.sync.inspect(FILE))
        assertEquals(0, documents.writes)
    }

    @Test
    fun `restoring brings the habits back and takes the file over`() = runBlocking {
        startWith("Read")
        val writer = saved().writer
        val picked = other.sync.inspect(FILE) as PickedFile.HasHabits

        assertEquals(SaveResult.SAVED, other.sync.restoreAndStart(FILE, picked.file))

        assertEquals(phone.backup.export().habits, other.backup.export().habits)
        assertNotEquals(writer, saved().writer)
    }

    @Test
    fun `restoring onto a phone with habits keeps both`() = runBlocking {
        startWith("Read")
        other.addHabit("Run")

        other.sync.restoreAndStart(FILE, saved())

        assertEquals(listOf("Run", "Read"), other.names())
        assertEquals(listOf("Run", "Read"), saved().habits.map { it.name })
    }

    @Test
    fun `restoring over a habit takes the file's details and the later entries`() = runBlocking {
        startWith("Read")
        val yesterday = today.minusDays(1)
        val habit = phone.db.habitDao().getAll().single().id
        phone.habits.setNumericEntry(habit, today, 5.0)
        other.backup.import(phone.backup.export())
        val copy = other.db.habitDao().getAll().single().id
        other.habits.updateHabit(copy) { it.copy(name = "Books", color = 2, frequency = HabitDetails.Frequency(3, 7)) }
        clock.advance(Duration.ofMinutes(1))
        phone.habits.setNumericEntry(habit, today, 25.0)
        phone.habits.setNumericEntry(habit, yesterday, 1.0)
        phone.habits.updateHabit(habit) { it.copy(name = "Read more", iconKey = "star", unit = "pages", frequency = HabitDetails.Frequency(5, 7)) }
        phone.habits.archiveHabit(habit)
        phone.sync.save()
        clock.advance(Duration.ofMinutes(1))
        other.habits.setNumericEntry(copy, yesterday, 2.0)

        other.sync.restoreAndStart(FILE, saved())

        val expected = phone.backup.export().habits.single()
        val restored = saved().habits.single()
        assertEquals(expected.copy(entries = emptyList()), restored.copy(entries = emptyList()))
        assertEquals(listOf(yesterday to 2.0, today to 25.0), restored.entries.map { it.date to it.numericValue })
        assertEquals(PickedFile.Ready(), other.sync.inspect(FILE))
    }

    private companion object {
        const val FILE = "habits"
    }
}
