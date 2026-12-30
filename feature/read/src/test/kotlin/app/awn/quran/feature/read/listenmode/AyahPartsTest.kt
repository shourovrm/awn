package app.awn.quran.feature.read.listenmode

import org.junit.Assert.assertEquals
import org.junit.Test

class AyahPartsTest {
    private val stop = "\u06DA"

    private fun words(count: Int, vararg stopsAfter: Int) =
        List(count) { index -> if (index + 1 in stopsAfter) "word$stop" else "word" }

    @Test
    fun aShortAyahIsOnePart() {
        assertEquals(listOf(0..15), ayahParts(words(16, 8)))
    }

    @Test
    fun aLongAyahEndsItsPartsAtStopSigns() {
        assertEquals(listOf(0..6, 7..18, 19..24), ayahParts(words(25, 7, 19)))
    }

    @Test
    fun aStopSignTooEarlyInAPartIsPassedOver() {
        assertEquals(listOf(0..7, 8..19), ayahParts(words(20, 3, 8)))
    }

    @Test
    fun wordsWithoutAStopSignAreCutAtTheLongestPart() {
        assertEquals(listOf(0..15, 16..31, 32..39), ayahParts(words(40)))
    }

    @Test
    fun aFewLastWordsStayWithThePartBeforeThem() {
        assertEquals(listOf(0..17), ayahParts(words(18, 16)))
    }

    @Test
    fun everyWordIsInExactlyOnePart() {
        for (count in 1..130) {
            val parts = ayahParts(words(count, 6, 13, 30, 47, 90))
            assertEquals((0 until count).toList(), parts.flatten())
        }
    }

    @Test
    fun theSharePlayedPicksThePart() {
        val ends = listOf(0.25f, 0.5f, 1f)
        assertEquals(0, partAt(0f, ends))
        assertEquals(1, partAt(0.25f, ends))
        assertEquals(2, partAt(0.9f, ends))
        assertEquals(2, partAt(1f, ends))
    }

    @Test
    fun eachPartGetsTheSentencesInItsStretch() {
        val shown = translationParts("One one. Two two. Six six.", listOf(0.34f, 0.67f, 1f))
        assertEquals(listOf("One one.", "Two two.", "Six six."), shown)
    }

    @Test
    fun aSentenceOverTwoPartsShowsInBoth() {
        val shown = translationParts("A long sentence that runs on. End.", listOf(0.3f, 0.8f, 1f))
        assertEquals("A long sentence that runs on.", shown[0])
        assertEquals("A long sentence that runs on.", shown[1])
        assertEquals("End.", shown[2])
    }

    @Test
    fun theStopsInsideAnAbbreviationDoNotCutASentence() {
        val shown = translationParts("Let him [i.e., the debtor] write. End", listOf(0.8f, 1f))
        assertEquals(listOf("Let him [i.e., the debtor] write.", "End"), shown)
    }

    @Test
    fun anAyahInOnePartKeepsItsWholeTranslation() {
        assertEquals(listOf("One. Two."), translationParts("One. Two.", listOf(1f)))
    }
}
