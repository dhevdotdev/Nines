package dev.dhev.nines.ui.settings

import android.app.Application
import androidx.lifecycle.viewModelScope
import dev.dhev.nines.data.sync.FakeDocuments
import dev.dhev.nines.data.sync.HabitsFileProblem
import dev.dhev.nines.data.sync.Phone
import dev.dhev.nines.data.sync.SteppingClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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
import java.time.Duration
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SyncViewModelTest {
    @get:Rule val folder = TemporaryFolder()

    private val clock = SteppingClock(Instant.parse("2026-12-23T08:00:00Z"))
    private val documents = FakeDocuments()
    private lateinit var phone: Phone
    private lateinit var other: Phone
    private lateinit var viewModel: SyncViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        phone = Phone(folder.newFolder(), documents, clock)
        other = Phone(folder.newFolder(), documents, clock)
        viewModel = SyncViewModel(phone.sync, phone.store, phone.changes, phone.checks, clock)
    }

    @After
    fun tearDown() {
        runBlocking { viewModel.viewModelScope.coroutineContext.job.cancelAndJoin() }
        phone.close()
        other.close()
        Dispatchers.resetMain()
    }

    private suspend fun stateWhere(condition: (SyncUiState) -> Boolean): SyncUiState = withTimeout(10_000) { viewModel.uiState.first { !it.isLoading && condition(it) } }

    @Test
    fun `creating a file saves to it and shows it`() = runBlocking {
        phone.addHabit("Read")
        viewModel.onAction(SyncAction.FileCreated(FILE))

        val state = stateWhere { it.message != null }

        assertEquals("Saved your habits", state.message)
        assertEquals(HabitsFileItem("$FILE.json", "Files", "Saved just now"), stateWhere { it.habitsFile?.saved != null }.habitsFile)
    }

    @Test
    fun `picking a file with habits asks, and cancelling changes nothing`() = runBlocking {
        other.addHabit("Read")
        other.sync.start(FILE)
        clock.advance(Duration.ofHours(2))
        val before = documents.files.getValue(FILE)
        viewModel.onAction(SyncAction.FilePicked(FILE))
        assertEquals(RestoreQuestion(habitCount = 1, phoneHasHabits = false, saved = "Saved 2 hours ago"), stateWhere { it.question != null }.question)

        viewModel.onAction(SyncAction.DismissQuestion)

        assertNull(stateWhere { it.question == null }.habitsFile)
        assertEquals(before, documents.files.getValue(FILE))
        assertEquals(emptyList<String>(), phone.names())
    }

    @Test
    fun `restoring adds the habits`() = runBlocking {
        other.addHabit("Read")
        other.sync.start(FILE)
        viewModel.onAction(SyncAction.FilePicked(FILE))
        stateWhere { it.question != null }

        viewModel.onAction(SyncAction.RestoreFromFile)

        stateWhere { it.habitsFile?.saved != null }
        assertEquals(listOf("Read"), phone.names())
    }

    @Test
    fun `replacing the file keeps only this phone's habits`() = runBlocking {
        other.addHabit("Read")
        other.sync.start(FILE)
        phone.addHabit("Run")
        viewModel.onAction(SyncAction.FilePicked(FILE))
        stateWhere { it.question?.phoneHasHabits == true }

        viewModel.onAction(SyncAction.ReplaceFile)

        stateWhere { it.habitsFile?.saved != null }
        assertEquals(listOf("Run"), phone.names())
        assertEquals(false, documents.files.getValue(FILE).contains("\"Read\""))
    }

    @Test
    fun `a file that is not Nines' own is refused`() = runBlocking {
        documents.files[FILE] = "my notes"
        viewModel.onAction(SyncAction.FilePicked(FILE))

        assertEquals("That isn't a Nines habits file, so Nines left it alone", stateWhere { it.message != null }.message)
        assertNull(viewModel.uiState.value.habitsFile)
        assertEquals("my notes", documents.files.getValue(FILE))
    }

    @Test
    fun `saving now reports a missing file, and stopping clears it`() = runBlocking {
        phone.sync.start(FILE)
        documents.files.clear()
        viewModel.onAction(SyncAction.SaveNow)
        assertEquals("Couldn't save just now", stateWhere { it.message != null }.message)
        assertEquals(HabitsFileProblem.CANNOT_OPEN, stateWhere { it.habitsFile?.problem != null }.habitsFile?.problem)

        viewModel.onAction(SyncAction.StopSaving)

        assertNull(stateWhere { it.habitsFile == null }.habitsFile)
    }

    @Test
    fun `the last save is told in words`() {
        val at = Instant.parse("2026-12-23T08:00:00Z")
        fun after(age: Duration) = savedAgo(at, at.plus(age))
        assertEquals("Saved just now", savedAgo(at.plusSeconds(5), at))
        assertEquals("Saved just now", after(Duration.ofSeconds(59)))
        assertEquals("Saved 1 minute ago", after(Duration.ofMinutes(1)))
        assertEquals("Saved 59 minutes ago", after(Duration.ofMinutes(59)))
        assertEquals("Saved 2 hours ago", after(Duration.ofMinutes(150)))
        assertEquals("Saved 1 day ago", after(Duration.ofHours(30)))
    }

    private companion object {
        const val FILE = "habits"
    }
}
