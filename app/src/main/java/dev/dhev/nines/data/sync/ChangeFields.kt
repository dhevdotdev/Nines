package dev.dhev.nines.data.sync

import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal class InvalidChangeException(message: String) : Exception(message)

/** Reads one JSON object strictly: a field of the wrong type is an error and never converted. */
internal class ChangeFields(private val json: JSONObject, private val path: String = "") {
    val names: List<String> get() = json.keys().asSequence().toList()

    fun has(name: String): Boolean = json.has(name)

    fun textOrNull(name: String): String? = read(name, "text") { it as? String }?.also {
        if (it.length > MAX_TEXT) invalid(name, "is longer than $MAX_TEXT characters")
    }

    fun text(name: String): String = textOrNull(name)?.takeIf { it.isNotBlank() } ?: invalid(name, "is missing")

    fun numberOrNull(name: String): Double? = read(name, "a number") { value -> (value as? Number)?.toDouble()?.takeIf { it.isFinite() } }

    fun wholeOrNull(name: String): Int? = read(name, "a whole number") { value -> (value as? Number)?.toDouble()?.takeIf { it == it.toInt().toDouble() }?.toInt() }

    fun whole(name: String): Int = wholeOrNull(name) ?: invalid(name, "is missing")

    fun date(name: String): LocalDate = try {
        LocalDate.parse(text(name))
    } catch (_: DateTimeParseException) {
        invalid(name, "is not a date like 2026-03-14")
    }

    fun <T> oneOfOrNull(name: String, values: Iterable<T>, key: (T) -> String): T? = textOrNull(name)?.let { given ->
        values.find { key(it) == given } ?: invalid(name, "can't be $given")
    }

    fun objectOrNull(name: String): ChangeFields? = read(name, "an object") { it as? JSONObject }?.let { ChangeFields(it, "$path$name.") }

    fun invalid(name: String, problem: String): Nothing = throw InvalidChangeException("$path$name $problem")

    private fun <T> read(name: String, expected: String, convert: (Any) -> T?): T? = if (json.isNull(name)) {
        null
    } else {
        convert(json.get(name)) ?: invalid(name, "is not $expected")
    }

    private companion object {
        const val MAX_TEXT = 1_000
    }
}
