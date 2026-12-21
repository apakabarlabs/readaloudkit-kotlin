package fm.apakabar.readaloudkit

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.time.measureTimedValue

class AlignmentTimingTest {
    @Test
    fun alignmentTiming() {
        val expected = "That censures falsely what they see aright".split(" ")
        val heard = expected.dropLast(1) + "arright"
        val quirks = RecognizerQuirks(mapOf("aright" to listOf("arright")))

        fun align() = SpokenWords.check(expected, heard, quirks, Elisions.none, null)
        repeat(100) { assertEquals(expected.size, align().pairs.size) }
        val samples =
            List(50) {
                val (result, elapsed) = measureTimedValue { align() }
                assertEquals(expected.size, result.pairs.size)
                elapsed
            }.sorted()
        println("Median alignment time " + (samples[24] + samples[25]) / 2)
    }
}
