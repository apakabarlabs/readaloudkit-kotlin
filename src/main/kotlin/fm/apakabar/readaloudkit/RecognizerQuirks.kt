package fm.apakabar.readaloudkit

import fm.apakabar.readalign.normalize
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Explicit spellings that one recognizer may return for particular written words.
 *
 * Quirks repair a named build's repeatable transcription behavior; they are not
 * general rules of pronunciation or language.
 */
class RecognizerQuirks(
    allowances: Map<String, List<Allowance>>,
    private val letterReplacements: Map<String, String>,
) {
    constructor(allowances: Map<String, List<Allowance>>) : this(allowances, emptyMap())

    /**
     * One permitted heard spelling, optionally limited by the preceding written word.
     *
     * An empty [after] limits it to the start of a check, where no written word comes
     * before: a take graded on its own begins there wherever it stands in the work.
     * Both spellings are normalized when the allowance is created.
     */
    class Allowance(
        heard: String,
        after: String? = null,
    ) {
        /** Spelling returned by the recognizer. */
        val heard: String = normalize(heard)

        /** The preceding written word this allowance requires: `null` for any, empty for none. */
        val after: String? = after?.let(::normalize)

        override fun equals(other: Any?): Boolean = other is Allowance && other.heard == heard && other.after == after

        override fun hashCode(): Int = 31 * heard.hashCode() + (after?.hashCode() ?: 0)

        override fun toString(): String = "Allowance(heard=$heard, after=$after)"
    }

    private val variants: Map<String, Set<Allowance>> =
        buildMap<String, MutableSet<Allowance>> {
            for ((written, allowed) in allowances) {
                getOrPut(normalize(written)) { mutableSetOf() }.addAll(allowed)
            }
        }

    /** Whether this set permits no recognizer substitutions. */
    val isEmpty: Boolean get() = variants.isEmpty() && letterReplacements.isEmpty()

    private fun replacingLetters(word: String): String =
        word.map { letterReplacements[it.toString()] ?: it.toString() }.joinToString("")

    /**
     * A published hearing table belongs to another recognizer build.
     *
     * @property requested The build the caller asked for.
     * @property published The build the table was published for.
     */
    data class WrongBuild(
        val requested: String,
        val published: String,
    ) : Exception("the hearing table was published for $published, not $requested")

    /**
     * Reports whether [heard] is an explicit allowance for [forWritten] after the written word [after],
     * `null` when no written word comes before.
     */
    fun allows(
        heard: String,
        forWritten: String,
        after: String? = null,
    ): Boolean {
        if (isEmpty) return false
        return allowsNormalized(normalize(heard), normalize(forWritten), after?.let(::normalize))
    }

    internal fun allowsNormalized(
        said: String,
        printed: String,
        company: String?,
    ): Boolean {
        val allowed = variants[printed].orEmpty()
        val equivalent =
            letterReplacements.isNotEmpty() && printed != said && replacingLetters(printed) == replacingLetters(said)
        val before = company.orEmpty()
        return equivalent || allowed.any { it.heard == said && (it.after == null || it.after == before) }
    }

    companion object {
        /** A quirk set that permits no substitutions. */
        val none = RecognizerQuirks(emptyMap<String, List<Allowance>>())

        /** Creates context-free quirks keyed by written spelling. */
        @JvmName("ofSpellings")
        @JvmOverloads
        operator fun invoke(
            allowances: Map<String, List<String>>,
            letterReplacements: Map<String, String> = emptyMap(),
        ): RecognizerQuirks =
            RecognizerQuirks(allowances.mapValues { (_, heard) -> heard.map { Allowance(it) } }, letterReplacements)

        /**
         * Decodes the hearing table the server publishes for one recognizer build.
         *
         * The document is `{"build": ..., "version": ..., "words": {written: [allowance]}}`,
         * each allowance `{"heard": ..., "after": ...}` with `after` optional. A missing
         * field, another shape or another type is refused, and so is a table published for
         * another build. A field the table does not know is read past, at any depth, so that
         * a field the server adds later does not stop a build already installed. A key
         * repeated within one object keeps one of its values; which one is not promised and
         * may differ between ports. The table is read as UTF-8, with or without a byte order
         * mark.
         *
         * This rests on a contract with the server: it may add a field, but never one that
         * changes the meaning of a field read here, such as one that narrows an allowance,
         * and it never renames or drops a field. An allowance whose `after` is misspelt is
         * read as an allowance with no `after`, allowed after any word.
         *
         * An empty `after` holds only at the start of a check. A version that reads it as a
         * word compares it with the word before and finds no match anywhere, so a table may
         * serve it to versions that predate it: they lose the allowance, but never widen it.
         *
         * @throws NotUTF8 when [data] is text in another encoding.
         * @throws WrongBuild when the table was published for another build than [build].
         * @throws SerializationException when [data] is not such a table.
         */
        fun decode(
            data: ByteArray,
            build: String,
        ): RecognizerQuirks {
            val table = objectOf(Json.parseToJsonElement(utf8(data)), "the hearing table")
            val header = header(table)
            val words = table["words"] ?: throw SerializationException("the hearing table has no words")
            val allowances = allowances(words)
            if (header.build != build) throw WrongBuild(requested = build, published = header.build)
            return RecognizerQuirks(allowances)
        }

        private class Header(
            val build: String,
            val version: String,
        )

        private fun header(table: JsonObject): Header {
            val build =
                string(table["build"], "build")
                    ?: throw SerializationException("the hearing table names no build")
            val version =
                string(table["version"], "version")
                    ?: throw SerializationException("the hearing table has no version")
            return Header(build = build, version = version)
        }

        private fun allowances(words: JsonElement): Map<String, List<Allowance>> =
            objectOf(words, "words").mapValues { (written, listed) ->
                val entries = listed as? JsonArray ?: throw SerializationException("$written is not an array")
                entries.map { allowance(it, written) }
            }

        private fun allowance(
            element: JsonElement,
            written: String,
        ): Allowance {
            val fields =
                element as? JsonObject
                    ?: throw SerializationException("an allowance for $written is not an object")
            val heard =
                string(fields["heard"], "heard for $written")
                    ?: throw SerializationException("an allowance for $written has no heard spelling")
            return Allowance(heard = heard, after = string(fields["after"], "after for $written"))
        }
    }
}
