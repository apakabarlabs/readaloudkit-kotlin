package fm.apakabar.readaloudkit

import fm.apakabar.readalign.Numerals
import fm.apakabar.readalign.WordMatch

/** A second comparison over whole gaps, invoked only after a failed strict reading. */
class ReadingFallback(
    private val quirks: RecognizerQuirks,
    private val numerals: Numerals?,
    private val accepted: (Gap) -> Set<Int>,
) {
    /** Words and matches use original indices. Only printed indices inside this gap can earn credit. */
    class Gap internal constructor(
        val expected: Map<Int, String>,
        val heard: Map<Int, String>,
        val matches: List<WordMatch>,
    )

    internal fun progress(
        expected: List<String>,
        heard: List<String>,
        elisions: Elisions,
        first: SpokenWords.Check,
    ): SpokenLineTracker.Progress {
        val second = first.refined(expected, heard, quirks, elisions, numerals)
        val checks = MutableList(expected.size) { WordCheck.WRONG }
        var printed = 0
        var spoken = 0
        val pending = mutableListOf<WordMatch>()

        fun review(
            end: Int,
            limit: Int,
        ) {
            if (printed >= end || spoken >= limit) return
            val gap =
                Gap(
                    (printed until end).associateWith { expected[it] },
                    (spoken until limit).associateWith { heard[it] },
                    pending.toList(),
                )
            for (word in accepted(gap)) {
                if (word in printed until end) checks[word] = WordCheck.CORRECT
            }
        }

        for ((index, match) in second.matches.withIndex()) {
            if (index in second.faithful) {
                review(match.expected.first, match.heard.first)
                pending.clear()
                for (word in match.expected) checks[word] = WordCheck.CORRECT
                printed = match.expected.last + 1
                spoken = match.heard.last + 1
            } else {
                pending.add(match)
                if (match.expected.count() == match.heard.count()) {
                    for (word in match.expected) checks[word] = WordCheck.CLOSE
                }
            }
        }
        review(expected.size, heard.size)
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
                SpokenWords.Reading(
                    expected.subList(printed, end),
                    heard.subList(spoken, limit),
                    expected.getOrNull(printed - 1),
                ),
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
