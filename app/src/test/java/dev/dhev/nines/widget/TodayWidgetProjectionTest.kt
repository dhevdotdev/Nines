package dev.dhev.nines.widget

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.local.NinesDatabase
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind
import dev.dhev.nines.ui.habits.todayHabitItems
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class TodayWidgetProjectionTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-23T08:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 12, 23)
    private lateinit var db: NinesDatabase
    private lateinit var habits: HabitRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NinesDatabase::class.java).allowMainThreadQueries().build()
        habits = HabitRepository(db.habitDao(), db.scheduleVersionDao(), db.entryDao(), clock)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `shows active habits only, in order, with today's status`() = runBlocking {
        val meditate = habits.createHabit("Meditate", HabitType.BOOLEAN, color = 1, iconKey = "meditate")
        val read = habits.createHabit(
            "Read",
            HabitType.NUMERICAL,
            color = 2,
            iconKey = "book",
            unit = "pages",
            targetValue = 20.0,
            targetKind = TargetKind.AT_LEAST,
        )
        val gone = habits.createHabit("Gone", HabitType.BOOLEAN, color = 3, iconKey = "run")
        habits.archiveHabit(gone)
        habits.toggleCompletion(meditate, today)
        habits.setNumericEntry(read, today, 12.0)

        val items = habits.todayHabitItems(clock)

        assertEquals(listOf("Meditate", "Read"), items.map { it.name })
        assertTrue(items[0].completed)
        assertEquals("Done", statusLine(items[0]))
        assertEquals("12/20 pages", statusLine(items[1]))
    }

    @Test
    fun `a boolean toggle from the widget uses the app's entry semantics and toggles back`() = runBlocking {
        val run = habits.createHabit("Run", HabitType.BOOLEAN, color = 1, iconKey = "run")

        habits.toggleCompletion(run, today)
        assertTrue(habits.todayHabitItems(clock).single().completed)

        habits.toggleCompletion(run, today)
        assertFalse(habits.todayHabitItems(clock).single().completed)
        assertEquals("To do", statusLine(habits.todayHabitItems(clock).single()))
    }
}
