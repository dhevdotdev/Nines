package dev.dhev.nines.ui.settings

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.backup.BackupRepository
import dev.dhev.nines.data.local.NinesDatabase
import dev.dhev.nines.data.local.RoomTransactions
import dev.dhev.nines.data.local.entity.HabitType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DataBackupViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: NinesDatabase
    private lateinit var viewModel: DataBackupViewModel
    private lateinit var file: File

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NinesDatabase::class.java).allowMainThreadQueries().build()
        val backup = BackupRepository(db, db.habitDao(), db.scheduleVersionDao(), db.entryDao())
        viewModel = DataBackupViewModel(backup, context.contentResolver, dispatcher)
        file = File.createTempFile("nines", ".json")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        db.close()
        file.delete()
    }

    /** Room runs transactions on its own executor, so the test dispatcher alone cannot tell when work is done. */
    private fun awaitMessage() {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (viewModel.message.value == null && System.nanoTime() < deadline) {
            dispatcher.scheduler.advanceUntilIdle()
            Thread.sleep(10)
        }
    }

    @Test
    fun `export writes the file then import reports nothing new`() = runTest(dispatcher) {
        HabitRepository(db.habitDao(), db.scheduleVersionDao(), db.entryDao(), RoomTransactions(db))
            .createHabit("Meditate", HabitType.BOOLEAN, color = 1, iconKey = "meditate")

        viewModel.exportTo(Uri.fromFile(file))
        awaitMessage()
        assertEquals("Exported your habits", viewModel.message.value)
        assertTrue(file.readText().contains("\"nines-export\""))

        viewModel.messageShown()
        viewModel.importFrom(Uri.fromFile(file))
        awaitMessage()
        assertEquals("Nothing new to import", viewModel.message.value)
    }

    @Test
    fun `importing a file that is not an export says so`() = runTest(dispatcher) {
        file.writeText("hello")

        viewModel.importFrom(Uri.fromFile(file))
        awaitMessage()

        assertEquals("This file is not a readable Nines export", viewModel.message.value)
    }
}
