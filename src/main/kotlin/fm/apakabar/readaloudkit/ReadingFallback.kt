package fm.apakabar.readaloudkit

import fm.apakabar.readalign.Numerals
import fm.apakabar.readalign.WordMatch

/** A second comparison using aligned printed and heard words, invoked only after a failed strict reading. */
class ReadingFallback(
    private val quirks: RecognizerQuirks,
    private val numerals: Numerals?,
    private val accepts: (Int, String, String) -> Boolean,
) {
    internal fun progress(
        expected: List<String>,
        heard: List<String>,
        elisions: Elisions,
        first: SpokenWords.Check,
    ): SpokenLineTracker.Progress {
        val second = first.refined(expected, heard, quirks, elisions, numerals)
        val checks = MutableList(expected.size) { WordCheck.WRONG }
        for ((index, match) in second.matches.withIndex()) {
            if (index in second.faithful) {
                for (word in match.expected) checks[word] = WordCheck.CORRECT
            } else if (match.expected.count() == match.heard.count()) {
                for ((word, other) in match.expected.zip(match.heard)) {
                    checks[word] =
                        if (accepts(word, expected[word], heard[other])) WordCheck.CORRECT else WordCheck.CLOSE
                }
            }
        }
        return SpokenLineTracker.Progress(checks)
    }
}

/** Realigns the gaps between faithful matches without reusing a spoken word. */
fun SpokenWords.Check.refined(
    expected: List<String>,
    heard: List<String>,
    quirks: RecognizerQuirks,
    elisions: Elisions,
    numerals: Numerals?,
): SpokenWords.Check {
    var printed = 0
    var spoken = 0
    val result = mutableListOf<WordMatch>()
    val accepted = mutableSetOf<Int>()

    fun gap(
        end: Int,
        limit: Int,
    ) {
        if (printed >= end || spoken >= limit) return
        val part =
            SpokenWords.check(
                expected.subList(printed, end),
                heard.subList(spoken, limit),
                quirks,
                elisions,
                numerals,
            )
        for ((index, match) in part.matches.withIndex()) {
            if (index in part.faithful) accepted.add(result.size)
            result.add(
                WordMatch(
                    (printed + match.expected.first)..(printed + match.expected.last),
                    (spoken + match.heard.first)..(spoken + match.heard.last),
                ),
            )
        }
    }
    for (index in faithful.sorted()) {
        val match = matches[index]
        gap(match.expected.first, match.heard.first)
        accepted.add(result.size)
        result.add(match)
        printed = match.expected.last + 1
        spoken = match.heard.last + 1
    }
    gap(expected.size, heard.size)
    return SpokenWords.Check(result, accepted)
}
