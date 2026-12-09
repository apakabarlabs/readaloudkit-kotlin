package fm.apakabar.readaloudkit

import fm.apakabar.readalign.Numerals
import java.text.BreakIterator

private const val CHARACTER_TABULATION = 0x09
private const val CARRIAGE_RETURN = 0x0D
private const val NEXT_LINE = 0x85

internal class Characters(
    val text: String,
) {
    private val iterator: BreakIterator = BreakIterator.getCharacterInstance()

    val bounds: IntArray =
        run {
            val bounds = mutableListOf(0)
            iterator.setText(text)
            var next = iterator.next()
            while (next != BreakIterator.DONE) {
                bounds.add(next)
                next = iterator.next()
            }
            bounds.toIntArray()
        }

    val count: Int get() = bounds.size - 1

    fun isLetter(index: Int): Boolean = Character.isAlphabetic(base(index))

    fun isFigure(index: Int): Boolean = index in 0 until count && Numerals.isFigure(cluster(index))

    fun isSign(index: Int): Boolean = Numerals.isSign(cluster(index))

    fun isPunctuation(index: Int): Boolean = Numerals.isPunctuation(cluster(index))

    private fun cluster(index: Int): String = text.substring(bounds[index], bounds[index + 1])

    fun isWhitespace(index: Int): Boolean {
        val base = base(index)
        return Character.isSpaceChar(base) || base in CHARACTER_TABULATION..CARRIAGE_RETURN || base == NEXT_LINE
    }

    fun isAll(
        index: Int,
        marks: Set<Int>,
    ): Boolean = text.substring(bounds[index], bounds[index + 1]).codePoints().allMatch { it in marks }

    private fun base(index: Int): Int {
        val cluster = text.substring(bounds[index], bounds[index + 1])
        val first = cluster.codePointAt(0)
        return if (Character.charCount(first) == cluster.length) {
            first
        } else {
            cluster
                .codePoints()
                .filter { !isPrependedToWhatFollows(it) }
                .findFirst()
                .orElse(first)
        }
    }

    private fun isPrependedToWhatFollows(codePoint: Int): Boolean {
        val aCharacterThatStandsAlone = " "
        val probe = Character.toString(codePoint) + aCharacterThatStandsAlone
        iterator.setText(probe)
        iterator.first()
        return iterator.next() == probe.length
    }
}
