package dev.dhev.nines.data.sync

import dev.dhev.nines.data.local.entity.ChangeAction
import dev.dhev.nines.data.local.entity.EntryState
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/** Reads the changes file. A change with a mistake becomes [ChangeRequest.Invalid], so the others still count. */
class ChangesFileCodec(looks: HabitLooks) {
    private val habitFields = HabitFieldsReader(looks)

    fun decode(text: String): ChangesFileContents = try {
        val root = wholeJsonObject(text)
        val version = root.optInt("version")
        when {
            root.optString("format") != FORMAT || version < 1 -> ChangesFileContents.Unreadable
            version > VERSION -> ChangesFileContents.NewerVersion
            else -> decodeChanges(root)
        }
    } catch (_: JSONException) {
        ChangesFileContents.Unreadable
    }

    /** Nines reports on a change by its id, so without unique ids it can't use the file. */
    private fun decodeChanges(root: JSONObject): ChangesFileContents {
        val items = root.getJSONArray("changes")
        val changes = List(items.length()) { items.getJSONObject(it) }.map { item ->
            val id = (item.opt("id") as? String)?.takeIf { it.isNotBlank() && it.length <= MAX_ID } ?: return ChangesFileContents.Unreadable
            decodeChange(id, item)
        }
        val unique = changes.distinctBy { it.id }.size == changes.size
        return if (unique) ChangesFileContents.Readable(changes) else ChangesFileContents.Unreadable
    }

    private fun decodeChange(id: String, item: JSONObject): Change {
        val action = ChangeAction.entries.find { it.key == item.opt("action") }
        val request = try {
            decodeRequest(action, ChangeFields(item))
        } catch (e: InvalidChangeException) {
            ChangeRequest.Invalid(e.message.orEmpty())
        }
        return Change(id = id, action = action, habit = item.opt("uuid") as? String, request = request)
    }

    private fun decodeRequest(action: ChangeAction?, fields: ChangeFields): ChangeRequest {
        if (action == null) fields.invalid("action", "is missing or unknown")
        val habit = fields.text("uuid")
        return when (action) {
            ChangeAction.SET_ENTRY -> ChangeRequest.SetEntry(
                date = fields.date("date"),
                from = fields.objectOrNull("from")?.let(::entryValue),
                to = fields.objectOrNull("to")?.let(::newEntryValue) ?: fields.invalid("to", "is missing"),
            )

            ChangeAction.CLEAR_ENTRY -> ChangeRequest.ClearEntry(fields.date("date"), fields.objectOrNull("from")?.let(::entryValue))

            ChangeAction.ADD_HABIT -> {
                if (!isUuid(habit)) fields.invalid("uuid", "is not a lowercase UUID")
                habitFields.newHabit(fields)
            }

            ChangeAction.EDIT_HABIT -> habitFields.edits(fields.objectOrNull("fields") ?: fields.invalid("fields", "is missing"))

            ChangeAction.ARCHIVE_HABIT -> ChangeRequest.ArchiveHabit

            ChangeAction.RESTORE_HABIT -> ChangeRequest.RestoreHabit
        }
    }

    private fun entryValue(fields: ChangeFields): EntryValue {
        val value = EntryValue(
            state = fields.oneOfOrNull("state", EntryState.entries) { it.name },
            numericValue = fields.numberOrNull("numericValue"),
            notes = fields.textOrNull("notes"),
            hasNotes = fields.has("notes"),
        )
        if (value.state == null && value.numericValue == null) fields.invalid("state", "or numericValue is needed")
        return value
    }

    private fun newEntryValue(fields: ChangeFields): EntryValue {
        val value = entryValue(fields)
        val amount = value.numericValue
        if (amount != null && amount < 0) fields.invalid("numericValue", "can't be negative")
        if (amount != null && value.state == EntryState.SKIPPED) fields.invalid("numericValue", "can't be set on a skipped day")
        return value
    }

    companion object {
        const val MAX_BYTES = 1024 * 1024
        private const val FORMAT = "nines-changes"
        private const val VERSION = 1
        private const val MAX_ID = 64
    }
}

private fun isUuid(text: String): Boolean = try {
    UUID.fromString(text).toString() == text
} catch (_: IllegalArgumentException) {
    false
}
