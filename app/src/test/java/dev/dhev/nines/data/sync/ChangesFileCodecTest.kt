package dev.dhev.nines.data.sync

import android.app.Application
import dev.dhev.nines.data.local.entity.ChangeAction
import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ChangesFileCodecTest {
    private val codec = ChangesFileCodec(looks)

    private fun decode(vararg changes: String) = codec.decode(changesFile(*changes))

    private fun single(change: String): Change = (decode(change) as ChangesFileContents.Readable).changes.single()

    private fun mistakeIn(change: String): String = (single(change).request as ChangeRequest.Invalid).detail

    @Test
    fun `an entry is read with its expected value`() {
        val change = single("""{"id":"a","action":"setEntry","uuid":"h","date":"2026-12-20","from":{"state":"SKIPPED"},"to":{"numericValue":25,"notes":"ok","createdAt":"ignored"}}""")

        assertEquals(
            ChangeRequest.SetEntry(
                date = LocalDate.of(2026, 12, 20),
                from = EntryValue(EntryState.SKIPPED, null),
                to = EntryValue(null, 25.0, "ok", hasNotes = true),
            ),
            change.request,
        )
        assertEquals("h", change.habit)
    }

    @Test
    fun `a new habit needs only a name, type and schedule`() {
        val change = single("""{"id":"a","action":"addHabit","uuid":"$NEW_HABIT","name":"Stretch","type":"BOOLEAN","schedule":{"targetNumerator":3,"targetDenominator":7}}""")

        assertEquals(
            ChangeRequest.AddHabit("Stretch", HabitType.BOOLEAN, null, looks.defaultColor, "fitness", null, ScheduleValue(3, 7, null, null)),
            change.request,
        )
    }

    @Test
    fun `an edit keeps what the writer expected`() {
        val change = single("""{"id":"a","action":"editHabit","uuid":"h","fields":{"name":{"from":"Read","to":"Read more"},"unit":{"from":"pages","to":null}}}""")

        assertEquals(ChangeRequest.EditHabit(name = Edit("Read", "Read more"), unit = Edit("pages", null)), change.request)
    }

    @Test
    fun `mistakes are named`() {
        val day = """"id":"a","action":"setEntry","uuid":"h","date":"2026-12-20""""
        val habit = """"id":"a","action":"addHabit","uuid":"$NEW_HABIT","name":"Run","type":"BOOLEAN""""
        val daily = """"schedule":{"targetNumerator":1,"targetDenominator":1}"""
        val mistakes = mapOf(
            """{"id":"a"}""" to "action is missing or unknown",
            """{"id":"a","action":"deleteHabit","uuid":"h"}""" to "action is missing or unknown",
            """{"id":"a","action":"archiveHabit"}""" to "uuid is missing",
            """{"id":"a","action":"archiveHabit","uuid":7}""" to "uuid is not text",
            """{"id":"a","action":"clearEntry","uuid":"h","date":"20 Dec"}""" to "date is not a date like 2026-03-14",
            """{$day}""" to "to is missing",
            """{$day,"to":{}}""" to "to.state or numericValue is needed",
            """{$day,"to":{"state":"DONE"}}""" to "to.state can't be DONE",
            """{$day,"to":{"numericValue":"25"}}""" to "to.numericValue is not a number",
            """{$day,"to":{"numericValue":-1}}""" to "to.numericValue can't be negative",
            """{$day,"to":{"state":"SKIPPED","numericValue":1}}""" to "to.numericValue can't be set on a skipped day",
            """{$day,"to":{"state":"COMPLETED","notes":"${"x".repeat(1_001)}"}}""" to "to.notes is longer than 1000 characters",
            """{$habit}""" to "schedule is missing",
            """{$habit,"schedule":{"targetNumerator":2,"targetDenominator":5}}""" to "schedule.targetNumerator and targetDenominator can't be 2 and 5",
            """{$habit,"schedule":{"targetNumerator":1.5,"targetDenominator":7}}""" to "schedule.targetNumerator is not a whole number",
            """{$habit,"schedule":{"targetNumerator":1,"targetDenominator":1,"targetValue":5}}""" to "schedule.targetValue and targetKind go together",
            """{$habit,$daily,"iconKey":"dragon"}""" to "iconKey can't be dragon",
            """{$habit,$daily,"color":255}""" to "color is not an opaque color",
            """{"id":"a","action":"addHabit","uuid":"run","name":"Run"}""" to "uuid is not a lowercase UUID",
            """{"id":"a","action":"editHabit","uuid":"h"}""" to "fields is missing",
            """{"id":"a","action":"editHabit","uuid":"h","fields":{}}""" to "fields is empty",
            """{"id":"a","action":"editHabit","uuid":"h","fields":{"type":{"from":"BOOLEAN","to":"NUMERICAL"}}}""" to "fields.type can't be edited",
            """{"id":"a","action":"editHabit","uuid":"h","fields":{"name":{"from":"Read"}}}""" to "fields.name needs from and to",
            """{"id":"a","action":"editHabit","uuid":"h","fields":{"name":{"from":"Read","to":" "}}}""" to "fields.name.to is missing",
        )

        assertEquals(mistakes, mistakes.mapValues { (change, _) -> mistakeIn(change) })
    }

    @Test
    fun `a mistake leaves the other changes readable`() {
        val file = decode("""{"id":"a"}""", """{"id":"b","action":"archiveHabit","uuid":"h"}""") as ChangesFileContents.Readable

        assertEquals(listOf("a", "b"), file.changes.map { it.id })
        assertEquals(ChangeRequest.ArchiveHabit, file.changes.last().request)
    }

    @Test
    fun `files Nines cannot report on are unreadable`() {
        val good = """{"id":"a","action":"archiveHabit","uuid":"h"}"""
        val texts = listOf(
            "",
            "my notes",
            "[]",
            """{"format":"nines-habits","version":1,"changes":[]}""",
            """{"format":"nines-changes","changes":[]}""",
            """{"format":"nines-changes","version":1}""",
            """{"format":"nines-changes","version":1,"changes":[1]}""",
            changesFile(good).dropLast(3),
            changesFile(good) + "}",
            """{"format":"nines-changes","version":1,"changes":[],"x":${"[".repeat(100_000)}${"]".repeat(100_000)}}""",
            changesFile("""{"action":"archiveHabit","uuid":"h"}"""),
            changesFile("""{"id":7,"action":"archiveHabit","uuid":"h"}"""),
            changesFile("""{"id":"${"x".repeat(65)}","action":"archiveHabit","uuid":"h"}"""),
            changesFile(good, good),
            changesFile("""{"id":"a","action":"setEntry","uuid":"h","date":"2026-12-20","to":{"numericValue":NaN}}"""),
        )

        assertEquals(texts.map { ChangesFileContents.Unreadable }, texts.map(codec::decode))
    }

    @Test
    fun `a newer version is recognized whatever it holds`() {
        assertEquals(ChangesFileContents.NewerVersion, codec.decode("""{"format":"nines-changes","version":2}"""))
    }

    @Test
    fun `the documented example has no mistakes`() {
        val document = File("../docs/changes-file.md").readText()
        val example = document.substringAfter("```json\n").substringBefore("\n```")
        val icons = document.substringAfter("<!-- icons -->").substringBefore("\n\n").split(",").map { it.trim(' ', '`', '.', '\n') }.toSet()
        val file = ChangesFileCodec(looks.copy(iconKeys = icons)).decode(example) as ChangesFileContents.Readable

        assertEquals(emptyList<ChangeRequest>(), file.changes.map { it.request }.filterIsInstance<ChangeRequest.Invalid>())
        assertTrue(file.changes.map { it.action }.toSet().size == ChangeAction.entries.size)
    }

    private companion object {
        const val NEW_HABIT = "5c0f7a52-6a0d-4a3e-9a51-0e6b1d2f3c4b"
    }
}

internal fun changesFile(vararg changes: String): String = """{"format":"nines-changes","version":1,"changes":[${changes.joinToString(",")}]}"""
