package dev.dhev.nines.data.backup

import dev.dhev.nines.data.local.entity.EntryState
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

object BackupCodec {
    private const val INDENT = 2

    fun encode(file: BackupFile): String = JSONObject()
        .put("format", BackupFile.FORMAT)
        .put("version", BackupFile.VERSION)
        .put("exportedAt", file.exportedAt.toString())
        .put("habits", JSONArray(file.habits.map(::encodeHabit)))
        .toString(INDENT)

    fun decode(text: String): BackupFile = try {
        val root = JSONObject(text)
        if (root.optString("format") != BackupFile.FORMAT) {
            throw BackupFormatException("This is not a Nines export")
        }
        val version = root.optInt("version", -1)
        if (version !in 1..BackupFile.VERSION) {
            throw BackupFormatException("This export was made by a newer version of Nines")
        }
        BackupFile(
            exportedAt = Instant.parse(root.getString("exportedAt")),
            habits = root.getJSONArray("habits").objects().map(::decodeHabit),
        )
    } catch (e: JSONException) {
        throw BackupFormatException("This file is not a readable Nines export", e)
    } catch (e: DateTimeParseException) {
        throw BackupFormatException("This export has a date Nines cannot read", e)
    } catch (e: IllegalArgumentException) {
        throw BackupFormatException("This export has a value Nines does not know", e)
    }

    internal fun encodeHabit(h: BackupHabit) = JSONObject()
        .put("uuid", h.uuid)
        .put("name", h.name)
        .put("type", h.type.name)
        .put("unit", h.unit ?: JSONObject.NULL)
        .put("color", h.color)
        .put("iconKey", h.iconKey)
        .put("backgroundStyleKey", h.backgroundStyleKey ?: JSONObject.NULL)
        .put("archivedAt", h.archivedAt?.toString() ?: JSONObject.NULL)
        .put("createdAt", h.createdAt.toString())
        .put("schedule", JSONArray(h.schedule.map(::encodeSchedule)))
        .put("entries", JSONArray(h.entries.map(::encodeEntry)))

    private fun encodeSchedule(s: BackupSchedule) = JSONObject()
        .put("effectiveFrom", s.effectiveFrom.toString())
        .put("targetNumerator", s.targetNumerator)
        .put("targetDenominator", s.targetDenominator)
        .put("targetValue", s.targetValue ?: JSONObject.NULL)
        .put("targetKind", s.targetKind?.name ?: JSONObject.NULL)

    private fun encodeEntry(e: BackupEntry) = JSONObject()
        .put("date", e.date.toString())
        .put("state", e.state.name)
        .put("numericValue", e.numericValue ?: JSONObject.NULL)
        .put("notes", e.notes ?: JSONObject.NULL)
        .put("tzOffsetMinutes", e.tzOffsetMinutes)
        .put("createdAt", e.createdAt.toString())
        .put("updatedAt", e.updatedAt.toString())

    internal fun decodeHabit(o: JSONObject) = BackupHabit(
        uuid = o.getString("uuid"),
        name = o.getString("name"),
        type = HabitType.valueOf(o.getString("type")),
        unit = o.optStringOrNull("unit"),
        color = o.getInt("color"),
        iconKey = o.getString("iconKey"),
        backgroundStyleKey = o.optStringOrNull("backgroundStyleKey"),
        archivedAt = o.optStringOrNull("archivedAt")?.let(Instant::parse),
        createdAt = Instant.parse(o.getString("createdAt")),
        schedule = o.getJSONArray("schedule").objects().map(::decodeSchedule),
        entries = o.getJSONArray("entries").objects().map(::decodeEntry),
    )

    private fun decodeSchedule(o: JSONObject) = BackupSchedule(
        effectiveFrom = LocalDate.parse(o.getString("effectiveFrom")),
        targetNumerator = o.getInt("targetNumerator"),
        targetDenominator = o.getInt("targetDenominator"),
        targetValue = o.optDoubleOrNull("targetValue"),
        targetKind = o.optStringOrNull("targetKind")?.let(TargetKind::valueOf),
    )

    private fun decodeEntry(o: JSONObject) = BackupEntry(
        date = LocalDate.parse(o.getString("date")),
        state = EntryState.valueOf(o.getString("state")),
        numericValue = o.optDoubleOrNull("numericValue"),
        notes = o.optStringOrNull("notes"),
        tzOffsetMinutes = o.getInt("tzOffsetMinutes"),
        createdAt = Instant.parse(o.getString("createdAt")),
        updatedAt = Instant.parse(o.getString("updatedAt")),
    )

    private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

    private fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONObject.optDoubleOrNull(key: String): Double? = if (isNull(key)) null else getDouble(key)
}
