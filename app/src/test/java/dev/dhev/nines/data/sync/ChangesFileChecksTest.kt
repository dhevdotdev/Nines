package dev.dhev.nines.data.sync

import android.app.Application
import dev.dhev.nines.data.local.entity.EntryState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ChangesFileChecksTest {
    @get:Rule val folder = TemporaryFolder()

    private val clock = SteppingClock(Instant.parse("2026-12-23T08:00:00Z"))
    private val today = LocalDate.of(2026, 12, 23)
    private val documents = FakeDocuments()
    private lateinit var phone: Phone
    private var habitId = 0L

    @Before
    fun setUp() = runBlocking {
        phone = Phone(folder.newFolder(), documents, clock)
        habitId = phone.addHabit("Run")
        phone.sync.start(HABITS)
        pickChangesFile()
    }

    @After
    fun tearDown() = phone.close()

    private suspend fun pickChangesFile() {
        documents.files[CHANGES] = changesFile()
        assertEquals(StartReading.STARTED, phone.changes.start(CHANGES))
        documents.reads.clear()
    }

    private suspend fun logged(): String {
        val uuid = checkNotNull(phone.habits.habit(habitId)).uuid
        return changesFile("""{"id":"a","action":"setEntry","uuid":"$uuid","date":"$today","from":null,"to":{"state":"COMPLETED"}}""")
    }

    private suspend fun state(): EntryState? = phone.habits.entryOn(habitId, today)?.state

    private fun looks(): Int = documents.reads.count { it == CHANGES }

    private suspend fun problem(): ChangesFileProblem? = checkNotNull(phone.changesStore.current()).problem

    @Test
    fun `a change the storage app fetches after the first look is applied by the next one, once`() = runTest {
        documents.fetchedByReading[CHANGES] = logged()

        phone.checks.check()
        assertNull(state())
        phone.checks.lookAgain()

        assertEquals(EntryState.COMPLETED, state())
        assertEquals(1, phone.db.changeDao().recent(Instant.EPOCH).size)
        assertEquals(3, looks())
    }

    @Test
    fun `the later looks come 3 and 10 seconds after the first`() = runTest {
        phone.checks.lookAgain()

        assertEquals(2, looks())
        assertEquals(10_000L, currentTime)
    }

    @Test
    fun `leaving the screen stops the later looks`() = runTest {
        val onScreen = launch { phone.checks.lookAgainAfterChecks() }
        documents.onRead = { if (looks() == 2) onScreen.cancel() }

        phone.checks.check()
        onScreen.join()

        assertEquals(2, looks())
    }

    @Test
    fun `a check on screen is followed up`() = runTest {
        val onScreen = launch { phone.checks.lookAgainAfterChecks() }
        documents.fetchedByReading[CHANGES] = logged()

        phone.checks.check()
        phone.db.changeDao().observeRecent(Instant.EPOCH).first { it.isNotEmpty() }

        assertEquals(EntryState.COMPLETED, state())
        onScreen.cancelAndJoin()
    }

    @Test
    fun `without a changes file there is nothing to look at again`() = runTest {
        phone.changes.stop()
        documents.reads.clear()

        phone.checks.check()
        val reads = documents.reads.toList()
        phone.checks.lookAgain()

        assertEquals(0, looks())
        assertEquals(reads, documents.reads)
        assertEquals(0L, currentTime)
    }

    @Test
    fun `looking again at an unreadable file is not a second failure, but a second check is`() = runTest {
        documents.files[CHANGES] = "{"

        phone.checks.check()
        phone.checks.lookAgain()
        assertNull(problem())

        phone.checks.check()
        assertEquals(ChangesFileProblem.NOT_READABLE, problem())
    }

    @Test
    fun `a file that turns readable on a later look clears the failure`() = runTest {
        documents.files[CHANGES] = "{"
        documents.fetchedByReading[CHANGES] = logged()
        phone.checks.check()
        phone.checks.lookAgain()
        assertEquals(EntryState.COMPLETED, state())

        documents.files[CHANGES] = "{"
        phone.checks.check()
        assertNull(problem())
    }

    private companion object {
        const val HABITS = "habits"
        const val CHANGES = "changes"
    }
}
