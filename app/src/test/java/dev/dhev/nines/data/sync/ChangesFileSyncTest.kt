package dev.dhev.nines.data.sync

import android.app.Application
import dev.dhev.nines.data.HabitDetails
import dev.dhev.nines.data.HabitEdit
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.local.EntryDao
import dev.dhev.nines.data.local.RoomTransactions
import dev.dhev.nines.data.local.entity.ChangeEntity
import dev.dhev.nines.data.local.entity.EntryEntity
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitEntity
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.SkipReason
import dev.dhev.nines.data.local.entity.TargetKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ChangesFileSyncTest {
    @get:Rule val folder = TemporaryFolder()

    private val clock = SteppingClock(Instant.parse("2026-12-01T08:00:00Z"))
    private val today = LocalDate.of(2026, 12, 23)
    private val documents = FakeDocuments()
    private lateinit var phone: Phone
    private lateinit var read: HabitEntity
    private lateinit var run: HabitEntity

    @Before
    fun setUp() = runBlocking {
        phone = Phone(folder.newFolder(), documents, clock)
        val readId = phone.habits.createHabit("Read", HabitType.NUMERICAL, color = -2, iconKey = "book", unit = "pages", targetValue = 20.0, targetKind = TargetKind.AT_LEAST)
        val runId = phone.addHabit("Run")
        read = habit(readId)
        run = habit(runId)
        clock.advance(Duration.ofDays(22))
        phone.sync.start(HABITS)
        documents.files[CHANGES] = changesFile()
        assertEquals(StartReading.STARTED, phone.changes.start(CHANGES))
    }

    @After
    fun tearDown() = phone.close()

    private suspend fun habit(id: Long): HabitEntity = checkNotNull(phone.habits.habit(id))

    private suspend fun entry(habit: HabitEntity, date: LocalDate = today): EntryEntity? = phone.habits.entryOn(habit.id, date)

    private suspend fun handled(id: String): ChangeEntity? = phone.db.changeDao().recent(Instant.EPOCH).find { it.id == id }

    private suspend fun send(vararg changes: String) {
        documents.files[CHANGES] = changesFile(*changes)
        phone.changes.sync()
    }

    /** Sends one change and returns why it was skipped, or null if it was applied. */
    private suspend fun outcomeOf(change: String): SkipReason? {
        send(change)
        val id = JSONObject(change).getString("id")
        return checkNotNull(handled(id)) { "$id was not handled" }.skipReason
    }

    private fun setEntry(id: String, habit: HabitEntity, to: String, from: String = "null", date: LocalDate = today) = """{"id":"$id","action":"setEntry","uuid":"${habit.uuid}","date":"$date","from":$from,"to":$to}"""

    private fun clearEntry(id: String, habit: HabitEntity, from: String, date: LocalDate = today) = """{"id":"$id","action":"clearEntry","uuid":"${habit.uuid}","date":"$date","from":$from}"""

    private fun edit(id: String, habit: HabitEntity, fields: String) = """{"id":"$id","action":"editHabit","uuid":"${habit.uuid}","fields":{$fields}}"""

    private fun onHabit(id: String, action: String, uuid: String) = """{"id":"$id","action":"$action","uuid":"$uuid"}"""

    private fun addHabit(id: String, uuid: String = NEW_HABIT, more: String = "") = """{"id":"$id","action":"addHabit","uuid":"$uuid","name":"Stretch","type":"BOOLEAN","schedule":{"targetNumerator":3,"targetDenominator":7}$more}"""

    private fun report(): JSONObject = JSONObject(documents.files.getValue(HABITS)).getJSONObject("changes")

    private fun reported(list: String): List<String> = report().getJSONArray(list).let { items -> List(items.length()) { items.getJSONObject(it).getString("id") } }

    @Test
    fun `an entry is logged, and the habits file has it and says so`() = runBlocking {
        assertNull(outcomeOf(setEntry("a", run, """{"state":"COMPLETED","notes":"5 km"}""")))

        assertEquals(EntryState.COMPLETED, entry(run)?.state)
        assertEquals("5 km", entry(run)?.notes)
        assertEquals(listOf("a"), reported("applied"))
        val file = (HabitsFileCodec.decode(documents.files.getValue(HABITS)) as HabitsFileContents.Readable).file
        assertEquals(1, file.habits.single { it.name == "Run" }.entries.size)
    }

    @Test
    fun `Nines works out whether a value meets the target`() = runBlocking {
        assertNull(outcomeOf(setEntry("a", read, """{"numericValue":12}""")))
        assertEquals(EntryState.IN_PROGRESS, entry(read)?.state)

        assertNull(outcomeOf(setEntry("b", read, """{"numericValue":25}""", from = """{"numericValue":12}""")))
        assertEquals(EntryState.COMPLETED, entry(read)?.state)
    }

    @Test
    fun `notes stay unless the change mentions them`() = runBlocking {
        outcomeOf(setEntry("a", read, """{"numericValue":12,"notes":"slow"}"""))
        assertNull(outcomeOf(setEntry("b", read, """{"state":"SKIPPED"}""", from = """{"numericValue":12}""")))
        assertEquals("slow", entry(read)?.notes)
        assertNull(entry(read)?.numericValue)

        assertNull(outcomeOf(setEntry("c", read, """{"numericValue":5,"notes":null}""", from = """{"state":"SKIPPED","notes":"slow"}""")))
        assertNull(entry(read)?.notes)
    }

    @Test
    fun `an entry is cleared`() = runBlocking {
        phone.habits.toggleCompletion(run.id, today)

        assertNull(outcomeOf(clearEntry("a", run, """{"state":"COMPLETED"}""")))
        assertNull(entry(run))
    }

    @Test
    fun `the phone wins when it has something else`() = runBlocking {
        phone.habits.setNumericEntry(read.id, today, 18.0)

        assertEquals(SkipReason.DIFFERENT_VALUE, outcomeOf(setEntry("a", read, """{"numericValue":25}""", from = """{"numericValue":12}""")))
        assertEquals(18, report().getJSONArray("skipped").getJSONObject(0).getJSONObject("found").getInt("numericValue"))
        assertEquals(SkipReason.DIFFERENT_VALUE, outcomeOf(setEntry("b", read, """{"numericValue":25}""")))
        assertEquals(SkipReason.DIFFERENT_VALUE, outcomeOf(clearEntry("c", read, "null")))
        assertEquals(SkipReason.DIFFERENT_VALUE, outcomeOf(clearEntry("d", read, """{"state":"IN_PROGRESS"}""")))
        assertEquals(18.0, entry(read)?.numericValue)

        assertEquals(SkipReason.DIFFERENT_VALUE, outcomeOf(setEntry("e", run, """{"state":"COMPLETED"}""", from = """{"state":"SKIPPED"}""")))
        assertTrue(report().getJSONArray("skipped").getJSONObject(0).isNull("found"))
        assertNull(entry(run))
    }

    @Test
    fun `a phone that already has the value needs no change`() = runBlocking {
        phone.habits.setNumericEntry(read.id, today, 25.0)
        val before = entry(read)

        assertNull(outcomeOf(setEntry("a", read, """{"numericValue":25}""", from = """{"numericValue":12}""")))
        assertEquals(before, entry(read))
        assertNull(outcomeOf(clearEntry("b", run, """{"state":"COMPLETED"}""")))
    }

    @Test
    fun `a habit is added and can be logged in the same file`() = runBlocking {
        send(addHabit("a"), """{"id":"b","action":"setEntry","uuid":"$NEW_HABIT","date":"$today","to":{"state":"COMPLETED"}}""")

        val habit = checkNotNull(phone.db.habitDao().getByUuid(NEW_HABIT))
        assertEquals(listOf("Stretch", HabitType.BOOLEAN, "fitness", looks.defaultColor), listOf(habit.name, habit.type, habit.iconKey, habit.color))
        assertEquals(3 to 7, phone.habits.scheduleEffectiveOn(habit.id, today)?.let { it.targetNumerator to it.targetDenominator })
        assertEquals(EntryState.COMPLETED, entry(habit)?.state)
    }

    @Test
    fun `an edit changes the fields it names, and a schedule only from today`() = runBlocking {
        val from = """{"targetNumerator":1,"targetDenominator":1,"targetValue":20,"targetKind":"AT_LEAST"}"""
        val to = """{"targetNumerator":5,"targetDenominator":7,"targetValue":30,"targetKind":"AT_LEAST"}"""
        assertNull(outcomeOf(edit("a", read, """"name":{"from":"Read","to":"Read books"},"schedule":{"from":$from,"to":$to}""")))

        val edited = habit(read.id)
        assertEquals(read.copy(name = "Read books"), edited)
        assertEquals(30.0, phone.habits.scheduleEffectiveOn(read.id, today)?.targetValue)
        assertEquals(20.0, phone.habits.scheduleEffectiveOn(read.id, today.minusDays(1))?.targetValue)
    }

    @Test
    fun `one field that differs stops the whole edit`() = runBlocking {
        val fields = """"name":{"from":"Read","to":"Read books"},"unit":{"from":"chapters","to":"minutes"}"""
        assertEquals(SkipReason.DIFFERENT_VALUE, outcomeOf(edit("a", read, fields)))

        assertEquals(read, habit(read.id))
        val found = report().getJSONArray("skipped").getJSONObject(0).getJSONObject("found")
        assertEquals("""{"unit":"pages"}""", found.toString())
    }

    @Test
    fun `habits are archived and restored`() = runBlocking {
        assertNull(outcomeOf(onHabit("a", "archiveHabit", run.uuid)))
        assertNotNull(habit(run.id).archivedAt)
        assertNull(outcomeOf(onHabit("b", "archiveHabit", run.uuid)))

        assertNull(outcomeOf(onHabit("c", "restoreHabit", run.uuid)))
        assertNull(habit(run.id).archivedAt)
        assertNull(outcomeOf(onHabit("d", "restoreHabit", run.uuid)))
    }

    @Test
    fun `changes that don't fit are skipped with the reason`() = runBlocking {
        assertEquals(SkipReason.INVALID, outcomeOf("""{"id":"a","action":"setEntry"}"""))
        assertEquals("uuid is missing", report().getJSONArray("skipped").getJSONObject(0).getString("detail"))
        assertEquals(SkipReason.UNKNOWN_HABIT, outcomeOf(onHabit("b", "archiveHabit", NEW_HABIT)))
        assertEquals(SkipReason.WRONG_KIND, outcomeOf(setEntry("c", run, """{"numericValue":5}""")))
        assertEquals(SkipReason.WRONG_KIND, outcomeOf(setEntry("d", read, """{"state":"COMPLETED"}""")))
        assertEquals(SkipReason.WRONG_KIND, outcomeOf(edit("e", run, """"unit":{"from":null,"to":"km"}""")))
        assertEquals(SkipReason.WRONG_KIND, outcomeOf(addHabit("f", more = ""","unit":"km"""")))
        assertEquals(SkipReason.DATE_OUT_OF_RANGE, outcomeOf(setEntry("g", run, """{"state":"COMPLETED"}""", date = today.plusDays(1))))
        assertEquals(SkipReason.DATE_OUT_OF_RANGE, outcomeOf(setEntry("h", run, """{"state":"COMPLETED"}""", date = LocalDate.of(2026, 11, 30))))
        assertNull(outcomeOf(addHabit("i")))
        assertEquals(SkipReason.HABIT_EXISTS, outcomeOf(addHabit("j")))
        assertNull(outcomeOf(onHabit("k", "archiveHabit", run.uuid)))
        assertEquals(SkipReason.HABIT_ARCHIVED, outcomeOf(setEntry("l", run, """{"state":"COMPLETED"}""")))
        assertEquals(SkipReason.HABIT_ARCHIVED, outcomeOf(edit("m", run, """"name":{"from":"Run","to":"Jog"}""")))
    }

    @Test
    fun `a mistake skips only its own change`() = runBlocking {
        send("""{"id":"a","action":"nonsense"}""", setEntry("b", run, """{"state":"COMPLETED"}"""))

        assertEquals(listOf("a"), reported("skipped"))
        assertEquals(listOf("b"), reported("applied"))
    }

    @Test
    fun `a change applies once, even after the user undoes it or an older copy returns`() = runBlocking {
        val change = setEntry("a", run, """{"state":"COMPLETED"}""")
        send(change)
        phone.habits.toggleCompletion(run.id, today)

        phone.changes.sync()
        assertNull(entry(run))
        send()
        send(change)
        assertNull(entry(run))
    }

    @Test
    fun `an id stays listed while the file has it, and for 30 days after`() = runBlocking {
        val change = setEntry("a", run, """{"state":"COMPLETED"}""")
        send(change)
        clock.advance(Duration.ofDays(40))
        send(change)
        assertEquals(listOf("a"), reported("applied"))

        send()
        assertEquals(emptyList<String>(), reported("applied"))

        send(change)
        assertEquals(listOf("a"), reported("applied"))
        assertEquals(1, phone.db.entryDao().getEntries(run.id).size)
    }

    @Test
    fun `a change applied just before a crash is reported by the next save`() = runBlocking {
        documents.files[CHANGES] = changesFile(setEntry("a", run, """{"state":"COMPLETED"}"""))
        documents.saving = false
        assertEquals(SaveResult.NOT_SAVED, phone.changes.sync())
        assertEquals(emptyList<String>(), reported("applied"))

        documents.saving = true
        assertEquals(SaveResult.SAVED, phone.changes.sync())
        assertEquals(listOf("a"), reported("applied"))
        assertEquals(1, phone.db.entryDao().getEntries(run.id).size)
    }

    @Test
    fun `a restored phone remembers what was applied`() = runBlocking {
        val change = setEntry("a", run, """{"state":"COMPLETED"}""")
        send(change, setEntry("b", run, """{"state":"SKIPPED"}"""))
        phone.habits.toggleCompletion(run.id, today)
        phone.sync.save()
        val other = Phone(folder.newFolder(), documents, clock)
        try {
            val picked = other.sync.inspect(HABITS) as PickedFile.HasHabits
            other.sync.restoreAndStart(HABITS, picked.file)
            other.changes.start(CHANGES)

            val id = checkNotNull(other.db.habitDao().getByUuid(run.uuid)).id
            assertNull(other.habits.entryOn(id, today))
            assertEquals(listOf("a"), reported("applied"))
            assertEquals(listOf("b"), reported("skipped"))
        } finally {
            other.close()
        }
    }

    @Test
    fun `picking the same habits file again also brings back what was applied`() = runBlocking {
        send(setEntry("a", run, """{"state":"COMPLETED"}"""))
        val other = Phone(folder.newFolder(), documents, clock)
        try {
            other.backup.import(phone.backup.export())
            val picked = other.sync.inspect(HABITS) as PickedFile.Ready
            other.sync.start(HABITS, picked.changes)

            assertEquals(listOf("a"), other.db.changeDao().ids())
        } finally {
            other.close()
        }
    }

    private suspend fun logDays(count: Int): List<LocalDate> = List(count) { today.minusDays(it.toLong()) }.onEach { phone.habits.toggleCompletion(run.id, it) }

    private fun clearing(days: List<LocalDate>) = days.map { clearEntry("clear $it", run, """{"state":"COMPLETED"}""", it) }.toTypedArray()

    private suspend fun daysLogged(): Int = phone.db.entryDao().getEntries(run.id).size

    @Test
    fun `clearing ten days needs no question`() = runBlocking {
        send(*clearing(logDays(10)))

        assertEquals(0, daysLogged())
    }

    @Test
    fun `clearing more than ten days holds every change until the user agrees`() = runBlocking {
        val days = logDays(11)
        send(setEntry("log", read, """{"numericValue":5}"""), *clearing(days))
        assertEquals(11, daysLogged())
        assertNull(entry(read))
        assertEquals(12, reported("waiting").size)
        assertEquals(11, phone.changesStore.current()?.clearsWaiting)
        phone.changes.sync()
        assertEquals(11, daysLogged())

        phone.changes.answer(clear = true)

        assertEquals(0, daysLogged())
        assertEquals(5.0, entry(read)?.numericValue)
        assertEquals(emptyList<String>(), reported("waiting"))
    }

    @Test
    fun `keeping the days declines the clears and applies the rest`() = runBlocking {
        send(setEntry("log", read, """{"numericValue":5}"""), *clearing(logDays(11)))

        phone.changes.answer(clear = false)

        assertEquals(11, daysLogged())
        assertEquals(5.0, entry(read)?.numericValue)
        assertEquals(SkipReason.DECLINED, handled("clear $today")?.skipReason)
        assertEquals(11, reported("skipped").size)
    }

    @Test
    fun `held days stay held while an older copy lists fewer of them`() = runBlocking {
        val clears = clearing(logDays(15))
        send(*clears)
        send(*clears.take(8).toTypedArray())
        assertEquals(15, daysLogged())
        assertEquals(8, phone.changesStore.current()?.clearsWaiting)

        send(*clears)
        assertEquals(15, daysLogged())
        assertEquals(15, phone.changesStore.current()?.clearsWaiting)
    }

    @Test
    fun `keeping the days covers the ones an older copy leaves out`() = runBlocking {
        val clears = clearing(logDays(15))
        send(*clears)
        documents.files[CHANGES] = changesFile(*clears.take(8).toTypedArray())
        phone.changes.answer(clear = false)

        send(*clears)
        assertEquals(15, daysLogged())
        assertEquals(15, reported("skipped").size)
    }

    @Test
    fun `keeping the days works while the file can't be read`() = runBlocking {
        val clears = clearing(logDays(11))
        send(*clears)
        documents.files -= CHANGES
        phone.changes.answer(clear = false)
        assertEquals(0, phone.changesStore.current()?.clearsWaiting)

        send(*clears)
        assertEquals(11, daysLogged())
    }

    @Test
    fun `clearing the days covers only the ones still listed`() = runBlocking {
        val clears = clearing(logDays(15))
        send(*clears)
        documents.files[CHANGES] = changesFile(*clears.take(8).toTypedArray())
        phone.changes.answer(clear = true)
        assertEquals(7, daysLogged())

        send(*clears)
        assertEquals(7, daysLogged())
        assertEquals(7, phone.changesStore.current()?.clearsWaiting)
    }

    @Test
    fun `a withdrawn batch stops the question and holds nothing else back`() = runBlocking {
        val days = logDays(12)
        send(*clearing(days.take(11)))

        send(setEntry("log", read, """{"numericValue":5}"""), *clearing(days.takeLast(1)))

        assertEquals(0, phone.changesStore.current()?.clearsWaiting)
        assertEquals(5.0, entry(read)?.numericValue)
        assertEquals(11, daysLogged())
    }

    @Test
    fun `an answer covers only the days it was asked about`() = runBlocking {
        val days = logDays(22)
        send(*clearing(days.take(11)))
        documents.files[CHANGES] = changesFile(*clearing(days))

        phone.changes.answer(clear = true)

        assertEquals(22, daysLogged())
        assertEquals(22, phone.changesStore.current()?.clearsWaiting)
    }

    @Test
    fun `a file broken twice in a row is reported, and applies nothing until it is fixed`() = runBlocking {
        val good = changesFile(setEntry("a", run, """{"state":"COMPLETED"}"""))
        documents.files[CHANGES] = good.dropLast(5)
        phone.changes.sync()
        assertTrue(report().isNull("fileProblem"))
        phone.changes.sync()
        assertEquals("NOT_READABLE", report().getString("fileProblem"))
        assertNull(entry(run))

        documents.files[CHANGES] = good
        phone.changes.sync()
        assertTrue(report().isNull("fileProblem"))
        assertNotNull(entry(run))
    }

    @Test
    fun `a file for a newer Nines is reported`() = runBlocking {
        documents.files[CHANGES] = """{"format":"nines-changes","version":2,"changes":[]}"""
        phone.changes.sync()

        assertEquals("NEWER_VERSION", report().getString("fileProblem"))
    }

    @Test
    fun `a file missing twice in a row is reported, and reading resumes when it returns`() = runBlocking {
        documents.files -= CHANGES
        phone.changes.sync()
        assertTrue(report().isNull("fileProblem"))
        phone.changes.sync()
        assertEquals("CANNOT_OPEN", report().getString("fileProblem"))

        send(setEntry("a", run, """{"state":"COMPLETED"}"""))
        assertTrue(report().isNull("fileProblem"))
        assertNotNull(entry(run))
    }

    @Test
    fun `a good read between two failed ones clears the count`() = runBlocking {
        documents.files -= CHANGES
        phone.changes.sync()
        send()
        documents.files -= CHANGES
        phone.changes.sync()

        assertTrue(report().isNull("fileProblem"))
    }

    @Test
    fun `a phone that another one replaced stops applying changes`() = runBlocking {
        val other = Phone(folder.newFolder(), documents, clock)
        try {
            clock.advance(Duration.ofMinutes(1))
            other.sync.start(HABITS)
            phone.sync.save()

            send(setEntry("a", run, """{"state":"COMPLETED"}"""))
            assertNull(entry(run))
        } finally {
            other.close()
        }
    }

    @Test
    fun `a phone that was replaced since its last save applies nothing`() = runBlocking {
        val other = Phone(folder.newFolder(), documents, clock)
        try {
            clock.advance(Duration.ofMinutes(1))
            other.sync.start(HABITS)

            send(setEntry("a", run, """{"state":"COMPLETED"}"""))

            assertNull(entry(run))
            assertEquals(HabitsFileProblem.OTHER_PHONE, phone.link().problem)
        } finally {
            other.close()
        }
    }

    @Test
    fun `an emptied phone applies nothing, and the habits file keeps its history`() = runBlocking {
        send(addHabit("a"))
        phone.db.clearAllTables()

        phone.changes.sync()

        assertEquals(emptyList<String>(), phone.names())
        assertEquals(HabitsFileProblem.HABITS_GONE, phone.link().problem)
        val file = (HabitsFileCodec.decode(documents.files.getValue(HABITS)) as HabitsFileContents.Readable).file
        assertEquals(listOf("Read", "Run", "Stretch"), file.habits.map { it.name })
    }

    /** Leaves the habits file as a storage app can while it writes a shorter copy over a longer one. */
    private fun halfWrite(): String = documents.files.getValue(HABITS).also { documents.files[HABITS] = it + it.takeLast(200) }

    @Test
    fun `changes wait while the habits file is half written, and nobody is said to have edited it`() = runBlocking {
        val whole = halfWrite()
        send(setEntry("a", run, """{"state":"COMPLETED"}"""))
        assertNull(entry(run))
        assertFalse(phone.link().replacedAnEdit)

        documents.files[HABITS] = whole
        phone.changes.sync()
        assertNotNull(entry(run))
        assertEquals(listOf("a"), reported("applied"))
        assertFalse(phone.link().replacedAnEdit)
    }

    @Test
    fun `changes apply once a damaged habits file has been replaced`() = runBlocking {
        halfWrite()
        send(setEntry("a", run, """{"state":"COMPLETED"}"""))
        clock.advance(Duration.ofMinutes(1))

        phone.changes.sync()

        assertNotNull(entry(run))
        assertEquals(listOf("a"), reported("applied"))
    }

    @Test
    fun `a replaced phone doesn't take a half written file back`() = runBlocking {
        val other = Phone(folder.newFolder(), documents, clock)
        try {
            clock.advance(Duration.ofMinutes(1))
            other.addHabit("Swim")
            other.sync.start(HABITS)
            halfWrite()
            val before = documents.files.getValue(HABITS)

            send(setEntry("a", run, """{"state":"COMPLETED"}"""))

            assertNull(entry(run))
            assertEquals(before, documents.files.getValue(HABITS))
        } finally {
            other.close()
        }
    }

    @Test
    fun `an emptied phone doesn't replace a half written file`() = runBlocking {
        phone.db.clearAllTables()
        phone.addHabit("Swim")
        halfWrite()
        val before = documents.files.getValue(HABITS)

        send(addHabit("a"))

        assertEquals(listOf("Swim"), phone.names())
        assertEquals(before, documents.files.getValue(HABITS))
    }

    @Test
    fun `an old change doesn't apply again after stopping and moving to another phone`() = runBlocking {
        send(onHabit("a", "archiveHabit", run.uuid))
        phone.habits.restoreHabit(run.id)
        clock.advance(Duration.ofDays(40))
        phone.changes.sync()
        phone.changes.stop()
        val other = Phone(folder.newFolder(), documents, clock)
        try {
            val picked = other.sync.inspect(HABITS) as PickedFile.HasHabits
            other.sync.restoreAndStart(HABITS, picked.file)
            assertEquals(listOf("a"), reported("applied"))
            other.changes.start(CHANGES)

            assertNull(other.db.habitDao().getByUuid(run.uuid)?.archivedAt)
        } finally {
            other.close()
        }
    }

    @Test
    fun `a change that arrives during a tap sees the tap`() = runBlocking {
        phone.habits.setNumericEntry(read.id, today, 12.0)
        documents.files[CHANGES] = changesFile(setEntry("a", read, """{"numericValue":25}""", from = """{"numericValue":12}"""))
        val entries = phone.db.entryDao()
        var sync: Job? = null
        val interrupted = object : EntryDao by entries {
            override suspend fun entryOn(habitId: Long, date: LocalDate): EntryEntity? = entries.entryOn(habitId, date).also {
                if (sync == null) {
                    sync = CoroutineScope(Dispatchers.IO).launch { phone.changes.sync() }
                    withTimeoutOrNull(500) { sync?.join() }
                }
            }
        }

        HabitRepository(phone.db.habitDao(), phone.db.scheduleVersionDao(), interrupted, RoomTransactions(phone.db), clock).incrementNumericEntry(read.id, today, 1.0)
        sync?.join()

        assertEquals(SkipReason.DIFFERENT_VALUE, handled("a")?.skipReason)
        assertEquals(13.0, entry(read)?.numericValue)
    }

    @Test
    fun `an edit saved on the phone keeps what a change set while it was open`() = runBlocking {
        val before = HabitDetails("Read", color = -2, iconKey = "book", unit = "pages", target = HabitDetails.Target(20.0, TargetKind.AT_LEAST))
        send(edit("a", read, """"name":{"from":"Read","to":"Read books"},"color":{"from":-2,"to":-3}"""))

        phone.habits.updateHabit(read.id, HabitEdit(before, before.copy(iconKey = "run", color = -4))::onto)

        assertEquals(read.copy(name = "Read books", iconKey = "run", color = -4), habit(read.id))
        assertEquals(1, phone.db.scheduleVersionDao().getVersions(read.id).size)
    }

    @Test
    fun `files that hold no changes are refused, and a file that can only be read is fine`() = runBlocking {
        documents.files["notes"] = "my notes"
        documents.files["newer"] = """{"format":"nines-changes","version":2}"""
        assertEquals(StartReading.NOT_CHANGES, phone.changes.start("notes"))
        assertEquals(StartReading.NOT_CHANGES, phone.changes.start(HABITS))
        assertEquals(StartReading.NEWER_VERSION, phone.changes.start("newer"))
        assertEquals(StartReading.CANNOT_OPEN, phone.changes.start("missing"))
        assertEquals(CHANGES, phone.changesStore.current()?.document)

        documents.files["second"] = changesFile()
        documents.readOnly = true
        assertEquals(StartReading.STARTED, phone.changes.start("second"))
        assertFalse(CHANGES in documents.held)
    }

    @Test
    fun `stopping gives up the file and keeps what was applied`() = runBlocking {
        val change = setEntry("a", run, """{"state":"COMPLETED"}""")
        send(change)
        phone.changes.stop()
        documents.files[CHANGES] = changesFile(change, setEntry("b", read, """{"numericValue":5}"""))
        phone.changes.sync()

        assertFalse(CHANGES in documents.held)
        assertNotNull(entry(run))
        assertNull(entry(read))
    }

    @Test
    fun `Nines never writes the changes file`() = runBlocking {
        val text = changesFile(setEntry("a", run, """{"state":"COMPLETED"}"""))
        send(setEntry("a", run, """{"state":"COMPLETED"}"""))
        phone.changes.stop()

        assertEquals(text, documents.files.getValue(CHANGES))
    }

    @Test
    fun `reminders follow the change`() = runBlocking {
        val nine = LocalTime.of(9, 0)
        phone.reminderSettings.configure(run.id, nine)
        phone.reminderSettings.activate(run.id, today, clock.instant())

        send(setEntry("a", run, """{"state":"COMPLETED"}"""))
        assertEquals(listOf(run.id), phone.notifications.cancelled)
        assertNull(phone.reminderSettings.get(run.id)?.activeDate)

        send(onHabit("b", "archiveHabit", run.uuid))
        assertEquals(listOf(run.id), phone.alarms.cancelled)
        phone.alarms.scheduled.clear()

        send(onHabit("c", "restoreHabit", run.uuid))
        assertEquals(listOf(run.id to nine), phone.alarms.scheduled)
    }

    @Test
    fun `a reminder for a day still open stays`() = runBlocking {
        phone.reminderSettings.configure(run.id, LocalTime.of(9, 0))
        phone.reminderSettings.activate(run.id, today, clock.instant())

        send(setEntry("a", run, """{"state":"COMPLETED"}""", date = today.minusDays(1)))

        assertEquals(today, phone.reminderSettings.get(run.id)?.activeDate)
        assertEquals(emptyList<Long>(), phone.notifications.cancelled)
    }

    private companion object {
        const val HABITS = "habits"
        const val CHANGES = "changes"
        const val NEW_HABIT = "5c0f7a52-6a0d-4a3e-9a51-0e6b1d2f3c4b"
    }
}
