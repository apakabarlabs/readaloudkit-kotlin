package fm.apakabar.readaloudkit

import com.charleskorn.kaml.YamlNode
import fm.apakabar.readalign.Numerals
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory
import kotlin.test.assertEquals

@Serializable
data class TrackerCases(
    val tests: List<TrackerCase>,
    val fallbacks: List<FallbackCase>,
    val corrections: List<CorrectionCase>,
) {
    companion object {
        val file: TrackerCases by lazy { Cases.load("tracker_tests.yaml", serializer<TrackerCases>()) }
        val all: List<TrackerCase> get() = file.tests
        val corrections: List<CorrectionCase> get() = file.corrections
    }
}

@Serializable
data class CorrectionCase(
    val name: String,
    val lines: List<String>,
    val quirks: Map<String, List<YamlNode>>? = null,
    @SerialName("interior_marks") val interiorMarks: String,
    val elisions: Map<String, List<String>>? = null,
    val heard: String,
    val corrected: String,
)

@Serializable
data class ExpectedAttempt(
    val word: String,
    val check: WordCheck,
)

@Serializable
data class TrackerCase(
    val name: String,
    val lines: List<String>,
    val quirks: Map<String, List<YamlNode>>? = null,
    @SerialName("interior_marks") val interiorMarks: String,
    val elisions: Map<String, List<String>>? = null,
    val language: String? = null,
    @SerialName("line_lengths") val lineLengths: List<Int>,
    val heard: String? = null,
    val checks: List<WordCheck>? = null,
    val complete: Boolean? = null,
    @SerialName("all_wrong") val allWrong: Boolean? = null,
    val attempts: List<ExpectedAttempt>? = null,
    val untried: List<String>? = null,
) {
    val tracker: SpokenLineTracker
        get() =
            SpokenLineTracker(
                lines = lines,
                quirks = Cases.quirks(quirks),
                elisions = Cases.elisions(elisions),
                tokenizer = Cases.tokenizer(interiorMarks),
                numerals = language?.let(Numerals::of),
            )
}

@Serializable
data class FallbackCase(
    val name: String,
    val line: String,
    val heard: String,
    val quirks: Map<String, List<YamlNode>>? = null,
    val gaps: List<Gap>,
    val checks: List<WordCheck>,
) {
    @Serializable
    data class Gap(
        val printed: Int,
        val spoken: Int,
        val expected: List<String>,
        val heard: List<String>,
        val matches: List<List<Int>>,
        val accept: List<Int>,
    )
}

class SpokenLineTrackerTests {
    @TestFactory
    fun checksGaps(): List<DynamicTest> =
        Cases.tests(TrackerCases.file.fallbacks, { it.name }) { case ->
            val remaining = case.gaps.iterator()
            val fallback =
                ReadingFallback(Cases.quirks(case.quirks), null) { gap ->
                    val wanted = remaining.next()
                    assertEquals(
                        wanted.expected.indices.associate { it + wanted.printed to wanted.expected[it] },
                        gap.expected,
                    )
                    assertEquals(wanted.heard.indices.associate { it + wanted.spoken to wanted.heard[it] }, gap.heard)
                    val matches =
                        gap.matches.map {
                            listOf(it.expected.first, it.expected.last + 1, it.heard.first, it.heard.last + 1)
                        }
                    assertEquals(wanted.matches, matches)
                    wanted.accept.toSet()
                }
            val tracker =
                SpokenLineTracker(
                    case.line,
                    RecognizerQuirks.none,
                    Elisions.none,
                    Cases.tokenizer(""),
                    null,
                    fallback,
                )
            assertEquals(case.checks, tracker.progress(case.heard).checks)
            assertEquals(false, remaining.hasNext())
        }

    @TestFactory
    fun `checks the reading`(): List<DynamicTest> =
        Cases.tests(TrackerCases.all, { it.name }) { case ->
            val tracker = case.tracker
            assertEquals(case.lineLengths, tracker.lineLengths)
            case.untried?.let { untried -> assertEquals(untried.map(::wordReadingState), tracker.untriedWordStates) }
            val heard = case.heard ?: return@tests
            val progress = tracker.progress(heard = heard)

            assertEquals(checkNotNull(case.checks) { "a heard case pins its checks" }, progress.checks)
            assertEquals(checkNotNull(case.complete) { "and whether it is complete" }, progress.isComplete)
            assertEquals(checkNotNull(case.allWrong) { "and whether it is all wrong" }, progress.isAllWrong)
            case.attempts?.let { attempts ->
                assertEquals(attempts.map { WordAttempt(word = it.word, check = it.check) }, tracker.attempts(progress))
            }
        }

    @TestFactory
    fun `answers with the table applied`(): List<DynamicTest> =
        Cases.tests(TrackerCases.corrections, { it.name }) { case ->
            val tracker =
                SpokenLineTracker(
                    lines = case.lines,
                    quirks = Cases.quirks(case.quirks),
                    elisions = Cases.elisions(case.elisions),
                    tokenizer = Cases.tokenizer(case.interiorMarks),
                    numerals = null,
                )

            assertEquals(case.corrected, tracker.corrected(case.heard))
        }
}
