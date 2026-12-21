package fm.apakabar.readaloudkit

import fm.apakabar.readalign.Numerals
import fm.apakabar.readalign.TranscriptAligner
import fm.apakabar.readalign.WordMatch
import fm.apakabar.readalign.normalize

private class AlignmentSpellings(
    private val normalize: (String) -> String,
) {
    private val values = mutableMapOf<String, String>()

    private var remainingChars = 8192

    fun spelling(word: String): String {
        values[word]?.let { return it }
        val result = normalize(word)
        val size = word.length + result.length
        if (size <= remainingChars) {
            remainingChars -= size
            values[word] = result
        }
        return result
    }
}

/** Decides whether recognized words faithfully represent the printed words. */
object SpokenWords {
    /**
     * The alignment between written and heard words and the aligned pairs accepted.
     *
     * Every index in [faithful] must exist in [matches].
     *
     * @property matches Every pair made by the aligner, including refused pairs.
     * @property faithful Indices into [matches] that count as faithfully spoken.
     */
    data class Check(
        val matches: List<WordMatch>,
        val faithful: Set<Int>,
    ) {
        /** Maps each accepted written-word index to the first heard index in its match. */
        val pairs: Map<Int, Int>
            get() =
                buildMap {
                    for (index in faithful) {
                        val match = matches[index]
                        for (word in match.expected) put(word, match.heard.first)
                    }
                }
    }

    /**
     * Aligns heard words with expected words and applies explicit recognizer quirks.
     *
     * [SpokenLineTracker.CLOSE_SIMILARITY_THRESHOLD] decides which words may be compared;
     * acceptance still requires a faithful spelling, the full form [elisions] gives for an
     * elided one, a number [numerals] reads as what was printed, or an explicit quirk. A
     * listed full form or quirk also pairs its words however unlike they look.
     */
    fun check(
        expected: List<String>,
        heard: List<String>,
        quirks: RecognizerQuirks,
        elisions: Elisions,
        numerals: Numerals?,
    ): Check = check(Reading(expected, heard, null), quirks, elisions, numerals)

    internal class Reading(
        val expected: List<String>,
        val heard: List<String>,
        val previous: String?,
    )

    internal fun check(
        reading: Reading,
        quirks: RecognizerQuirks,
        elisions: Elisions,
        numerals: Numerals?,
        normalizeWord: (String) -> String = ::normalize,
    ): Check {
        val expected = reading.expected
        val heard = reading.heard
        val previous = reading.previous
        val spellings = AlignmentSpellings(normalizeWord)
        val matches =
            TranscriptAligner.pair(
                expected = expected,
                heard = heard,
                threshold = SpokenLineTracker.CLOSE_SIMILARITY_THRESHOLD,
                equivalent = { written, said, preceding ->
                    val printedWord = spellings.spelling(written)
                    val heardWord = spellings.spelling(said)
                    val before = (preceding ?: previous)?.let(spellings::spelling)
                    quirks.allowsNormalized(heardWord, printedWord, before) ||
                        elisions.allowsNormalized(heardWord, printedWord)
                },
                numerals = numerals,
            )
        val faithful = mutableSetOf<Int>()
        for ((index, match) in matches.withIndex()) {
            val said = match.heard.joinToString(" ") { heard[it] }
            val written = match.expected.joinToString(" ") { expected[it] }
            val before = if (match.expected.first > 0) expected[match.expected.first - 1] else previous
            if (SpokenLineTracker.isFaithful(said, to = written, elisions = elisions, numerals = numerals) ||
                quirks.allows(said.replace(" ", ""), forWritten = written.replace(" ", ""), after = before)
            ) {
                faithful.add(index)
            }
        }
        return Check(matches = matches, faithful = faithful)
    }
}
