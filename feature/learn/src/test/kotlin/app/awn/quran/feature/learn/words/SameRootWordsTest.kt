package app.awn.quran.feature.learn.words

import app.awn.quran.core.data.RootWord
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.learn.session.RoundTripFrequency
import org.junit.Assert.assertEquals
import org.junit.Test

class SameRootWordsTest {

    private val frequency = RoundTripFrequency(formCount = 100)

    /** One word per rank, most frequent first, as wordsOfRoot lists them. */
    private fun wordsOfRoot(vararg ranks: Int): List<RootWord> = ranks.map {
        RootWord(WordKey(2, it, 1), occurrences = 100 - it)
    }

    private fun learning(rank: Int) = card(rank, FsrsState.Learning.value)

    private fun known(rank: Int) = card(rank, FsrsState.Review.value)

    /** A Review card due 30 days after its review at day zero is known; a Learning card is not. */
    private fun card(rank: Int, state: Int): WordCard =
        WordCard(
            rank = rank,
            stability = 10.0,
            difficulty = 5.0,
            due = if (state == FsrsState.Review.value) DAY_MILLIS * 30 else DAY_MILLIS,
            lastReview = 0L,
            reps = 3,
            lapses = 0,
            state = state,
            step = 0,
            metAt = 0L,
            lastQuestionType = null,
        )

    @Test
    fun knownWordsComeFirstThenTheOthersInFrequencyOrderAndThreeAtMost() {
        val words = wordsOfRoot(1, 2, 3, 4, 5, 6)
        val cards =
            mapOf(
                1 to learning(1),
                2 to known(2),
                3 to known(3),
                4 to learning(4),
                6 to known(6),
            )

        val keys = sameRootWordKeys(words, frequency, cards, newRank = 9)

        assertEquals(listOf(WordKey(2, 2, 1), WordKey(2, 3, 1), WordKey(2, 6, 1)), keys)
    }

    @Test
    fun aLearningWordFillsTheRoomAKnownWordLeaves() {
        val words = wordsOfRoot(1, 2, 3)
        val cards = mapOf(1 to learning(1), 3 to known(3))

        val keys = sameRootWordKeys(words, frequency, cards, newRank = 9)

        assertEquals(listOf(WordKey(2, 3, 1), WordKey(2, 1, 1)), keys)
    }

    @Test
    fun theNewWordItselfIsNeverNamed() {
        val words = wordsOfRoot(1, 2)
        val cards = mapOf(1 to known(1), 2 to known(2))

        val keys = sameRootWordKeys(words, frequency, cards, newRank = 1)

        assertEquals(listOf(WordKey(2, 2, 1)), keys)
    }

    @Test
    fun wordsNotMetGiveNoSameRootWord() {
        assertEquals(
            emptyList<WordKey>(),
            sameRootWordKeys(wordsOfRoot(1, 2), frequency, emptyMap(), newRank = 9),
        )
    }

    private companion object {
        const val DAY_MILLIS = 86_400_000L
    }
}
