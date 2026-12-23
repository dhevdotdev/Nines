package dev.dhev.nines.data.sync

import android.app.Application
import dev.dhev.nines.data.backup.BackupEntry
import dev.dhev.nines.data.backup.BackupHabit
import dev.dhev.nines.data.backup.BackupSchedule
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitType
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class HabitsFileCodecTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val created = Instant.parse("2026-12-20T08:00:00Z")

    private fun habit(archivedAt: Instant? = null) = BackupHabit(
        uuid = "a",
        name = "Read",
        type = HabitType.BOOLEAN,
        unit = null,
        color = 1,
        iconKey = "book",
        backgroundStyleKey = null,
        archivedAt = archivedAt,
        createdAt = created,
        schedule = listOf(BackupSchedule(LocalDate.of(2026, 12, 20), 1, 1, null, null)),
        entries = (20..23).map {
            BackupEntry(LocalDate.of(2026, 12, it), EntryState.COMPLETED, null, null, 0, created, created)
        },
    )

    private fun encode(habit: BackupHabit) = HabitsFileCodec.encode(HabitsFile("phone", created, listOf(habit)), today, ZoneOffset.UTC)

    @Test
    fun `a file reads back as it was written`() {
        val file = HabitsFile("phone", created, listOf(habit(), habit(archivedAt = created).copy(uuid = "b")))

        assertEquals(HabitsFileContents.Readable(file), HabitsFileCodec.decode(HabitsFileCodec.encode(file, today, ZoneOffset.UTC)))
    }

    @Test
    fun `each active habit carries its score and streak for the day`() {
        val root = JSONObject(encode(habit()))
        val written = root.getJSONArray("habits").getJSONObject(0)

        assertEquals("2026-12-23", root.getString("scoresFor"))
        assertEquals(4, written.getInt("streak"))
        assertEquals("DAYS", written.getString("streakUnit"))
        assertTrue(written.getDouble("score") in 0.0..1.0)
        assertTrue(written.getDouble("score") > 0.0)
    }

    @Test
    fun `the file names the phone's time zone`() {
        val text = HabitsFileCodec.encode(HabitsFile("phone", created, emptyList()), today, ZoneId.of("Asia/Tokyo"))

        assertEquals("Asia/Tokyo", JSONObject(text).getString("timeZone"))
    }

    @Test
    fun `an archived habit has no score or streak`() {
        val written = JSONObject(encode(habit(archivedAt = created))).getJSONArray("habits").getJSONObject(0)

        assertTrue(written.isNull("score") && written.isNull("streak") && written.isNull("streakUnit"))
    }

    @Test
    fun `scores in the file are ignored when it is read`() {
        val edited = JSONObject(encode(habit()))
        edited.getJSONArray("habits").getJSONObject(0).put("score", "lots").put("streak", -4)

        assertEquals(HabitsFileContents.Readable(HabitsFile("phone", created, listOf(habit()))), HabitsFileCodec.decode(edited.toString()))
    }

    @Test
    fun `anything incomplete or malformed is unknown`() {
        val text = encode(habit())
        listOf(
            text.dropLast(20),
            text + text.takeLast(20),
            text.dropLast(1) + ",\"x\":" + "[".repeat(100_000) + "]".repeat(100_000) + "}",
            "[]",
            text.replace("2026-12-21", "yesterday"),
            text.replace("COMPLETED", "MAYBE"),
            text.replace("\"writer\"", "\"author\""),
        ).forEach { assertEquals(HabitsFileContents.Unknown, HabitsFileCodec.decode(it)) }
    }
}
