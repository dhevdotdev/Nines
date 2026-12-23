package dev.dhev.nines.data.sync

import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.StringReader

private const val MAX_DEPTH = 32

/**
 * Reads [text] as one JSON object. [JSONObject] alone would ignore anything after the object, and
 * overflow the stack on deep nesting, so [JsonReader] checks the text first.
 */
internal fun wholeJsonObject(text: String): JSONObject {
    try {
        JsonReader(StringReader(text)).use { it.checkWhole() }
    } catch (e: IOException) {
        throw JSONException("Not JSON").apply { initCause(e) }
    }
    return JSONObject(text)
}

private fun JsonReader.checkWhole() {
    var depth = 0
    do {
        when (peek()) {
            JsonToken.BEGIN_OBJECT -> beginObject().also { depth++ }
            JsonToken.BEGIN_ARRAY -> beginArray().also { depth++ }
            JsonToken.END_OBJECT -> endObject().also { depth-- }
            JsonToken.END_ARRAY -> endArray().also { depth-- }
            JsonToken.NAME -> nextName()
            else -> skipValue()
        }
        if (depth > MAX_DEPTH) throw JSONException("Nested too deep")
    } while (depth > 0)
    if (peek() != JsonToken.END_DOCUMENT) throw JSONException("Text after the end")
}
