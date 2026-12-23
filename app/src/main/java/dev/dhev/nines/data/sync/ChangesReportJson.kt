package dev.dhev.nines.data.sync

import dev.dhev.nines.data.local.entity.ChangeEntity
import dev.dhev.nines.data.local.entity.SkipReason
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** An unopenable changes file is left out of the report, since the next read may well succeed. */
internal fun encodeReport(report: ChangesReport): JSONObject {
    val (applied, skipped) = report.handled.partition { it.skipReason == null }
    return JSONObject()
        .put("fileProblem", report.fileProblem?.takeIf { it != ChangesFileProblem.CANNOT_OPEN }?.name ?: JSONObject.NULL)
        .put("waiting", JSONArray(report.waiting.map { JSONObject().put("id", it).put("reason", "ASKING_USER") }))
        .put("applied", JSONArray(applied.map(::encodeHandled)))
        .put("skipped", JSONArray(skipped.map(::encodeHandled)))
}

private fun encodeHandled(change: ChangeEntity): JSONObject = JSONObject()
    .put("id", change.id)
    .put("at", change.handledAt.toString())
    .apply {
        change.skipReason?.let { put("reason", it.name) }
        change.detail?.let { put("detail", it) }
        if (change.skipReason == SkipReason.DIFFERENT_VALUE) put("found", change.found?.let(::JSONObject) ?: JSONObject.NULL)
    }

/** Only what was handled. Changes that were waiting are asked about again. */
internal fun decodeReport(report: JSONObject) = ChangesReport(
    handled = listOf("applied", "skipped").flatMap { name ->
        val changes = report.getJSONArray(name)
        List(changes.length()) { decodeHandled(changes.getJSONObject(it)) }
    },
)

private fun decodeHandled(change: JSONObject) = ChangeEntity(
    id = change.getString("id"),
    handledAt = Instant.parse(change.getString("at")),
    skipReason = if (change.has("reason")) SkipReason.valueOf(change.getString("reason")) else null,
    detail = if (change.has("detail")) change.getString("detail") else null,
    found = change.optJSONObject("found")?.toString(),
    inFile = false,
)
