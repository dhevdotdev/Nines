package dev.dhev.nines.ui.settings

import android.app.Application
import androidx.lifecycle.viewModelScope
import dev.dhev.nines.data.local.entity.ChangeAction
import dev.dhev.nines.data.local.entity.ChangeEntity
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.SkipReason
import dev.dhev.nines.data.sync.FakeDocuments
import dev.dhev.nines.data.sync.Phone
import dev.dhev.nines.data.sync.SteppingClock
import dev.dhev.nines.data.sync.changesFile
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
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ChangesViewModelTest {
    @get:Rule val folder = TemporaryFolder()

    private val now = Instant.parse("2026-12-23T08:00:00Z")
    private val today = LocalDate.of(2026, 12, 23)
    private val clock = SteppingClock(now)
    private val documents = FakeDocuments()
    private lateinit var phone: Phone
    private lateinit var viewModel: ChangesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        phone = Phone(folder.newFolder(), documents, clock)
        viewModel = ChangesViewModel(phone.changes, phone.changesStore, phone.store, phone.reports, clock)
    }

    @After
    fun tearDown() {
        runBlocking { viewModel.viewModelScope.coroutineContext.job.cancelAndJoin() }
        phone.close()
        Dispatchers.resetMain()
    }

    private suspend fun stateWhere(condition: (ChangesUiState) -> Boolean): ChangesUiState = withTimeout(10_000) { viewModel.uiState.first { !it.isLoading && condition(it) } }

    @Test
    fun `picking a file reads it and lists the results`() = runBlocking {
        phone.addHabit("Run")
        val uuid = phone.db.habitDao().getAll().single().uuid
        phone.sync.start("habits")
        documents.files["changes"] = changesFile(
            """{"id":"a","action":"setEntry","uuid":"$uuid","date":"$today","to":{"state":"COMPLETED"}}""",
            """{"id":"b","action":"clearEntry","uuid":"$uuid","date":"$today"}""",
        )
        viewModel.onAction(ChangesAction.FilePicked("changes"))

        val state = stateWhere { it.changes.size == 2 && it.message != null && it.file != null }

        assertEquals("Reading changes from that file", state.message)
        assertEquals(ChangesFileItem("changes.json", "Files", applied = 1, skipped = 1), state.file)
        assertEquals(
            listOf(
                ChangeItem("b", "Clear Run on 23 Dec", "Skipped. This phone had something else", isSkipped = true),
                ChangeItem("a", "Mark Run as done on 23 Dec", "Applied just now", isSkipped = false),
            ),
            state.changes,
        )

        viewModel.onAction(ChangesAction.StopReading)
        assertNull(stateWhere { it.file == null }.file)
    }

    @Test
    fun `a file without changes is refused`() = runBlocking {
        phone.sync.start("habits")
        documents.files["notes"] = "my notes"
        viewModel.onAction(ChangesAction.FilePicked("notes"))

        val state = stateWhere { it.message != null }

        assertEquals("That isn't a Nines changes file", state.message)
        assertNull(state.file)
    }

    @Test
    fun `every kind of change has a title`() {
        fun title(change: ChangeEntity) = change.toItem(now, today).title
        val change = ChangeEntity(id = "x", handledAt = now, habitName = "Read", date = today, unit = "pages", inFile = true)
        assertEquals("Set Read to 25 pages on 23 Dec", title(change.copy(action = ChangeAction.SET_ENTRY, numericValue = 25.0)))
        assertEquals("Mark Read as skipped on 23 Dec", title(change.copy(action = ChangeAction.SET_ENTRY, state = EntryState.SKIPPED)))
        assertEquals("Clear Read on 3 Dec 2025", title(change.copy(action = ChangeAction.CLEAR_ENTRY, date = LocalDate.of(2025, 12, 3))))
        assertEquals("Add Read", title(change.copy(action = ChangeAction.ADD_HABIT)))
        assertEquals("Edit Read (name, schedule)", title(change.copy(action = ChangeAction.EDIT_HABIT, editedFields = "name, schedule")))
        assertEquals("Archive a habit", title(change.copy(action = ChangeAction.ARCHIVE_HABIT, habitName = null)))
        assertEquals("Restore Read", title(change.copy(action = ChangeAction.RESTORE_HABIT)))
        assertEquals("Change x", title(change.copy(action = null)))
    }

    @Test
    fun `an invalid change says what is wrong`() {
        val change = ChangeEntity(id = "x", handledAt = now, skipReason = SkipReason.INVALID, detail = "to is missing", inFile = true)

        assertEquals("Skipped. It has a mistake: to is missing", change.toItem(now, today).result)
    }
}
