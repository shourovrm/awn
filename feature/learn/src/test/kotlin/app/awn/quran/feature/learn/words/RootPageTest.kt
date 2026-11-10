package app.awn.quran.feature.learn.words

import app.awn.quran.core.data.RootWord
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.learn.session.FakeInfoSource
import app.awn.quran.feature.learn.session.RoundTripFrequency
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RootPageTest {

    private val root = WordRoot(id = 1356, letters = "ر ح م", quranWordCount = 300)
    private val frequency = RoundTripFrequency(formCount = 100)
    private val infoSource =
        FakeInfoSource(meanings = mapOf(3 to "the Merciful", 7 to "mercy", 9 to "compassion"))

    /** The words of the root, most frequent first: rank 7 (40 times), rank 3 (25), rank 9 (5). */
    private val words =
        listOf(
            RootWord(WordKey(2, 7, 1), 40),
            RootWord(WordKey(2, 3, 1), 25),
            RootWord(WordKey(2, 9, 1), 5),
        )

    private fun pageWith(cards: Map<Int, WordCard>): RootPage = runBlocking {
        rootPageOf(root, words, frequency, cards, infoSource)
    }

    @Test
    fun rowsKeepTheFrequencyOrderWithTheirMeaningAndCount() {
        val page = pageWith(emptyMap())

        assertEquals(listOf(7, 3, 9), page.rows.map { it.rank })
        assertEquals(listOf("mercy", "the Merciful", "compassion"), page.rows.map { it.meaning })
        assertEquals(listOf(40, 25, 5), page.rows.map { it.occurrences })
    }

    @Test
    fun aWordWithoutACardIsNewAndTheChipsFollowTheCards() {
        val page = pageWith(mapOf(3 to card(3, FsrsState.Review.value), 9 to card(9, lapses = 3)))

        assertEquals(
            listOf(RootWordChip.New, RootWordChip.Known, RootWordChip.Weak),
            page.rows.map { it.chip },
        )
    }

    @Test
    fun aWordMetButNotKnownIsLearning() {
        assertEquals(RootWordChip.Learning, rootWordChipOf(card(9)))
    }

    @Test
    fun theHeaderCountsKnownWordsAndTheNewRanksAreTheUnmetOnes() {
        val page = pageWith(mapOf(3 to card(3, FsrsState.Review.value)))

        assertEquals(1, page.knownCount)
        assertEquals(listOf(7, 9), page.newRanks)
        assertEquals(3, page.rows.size)
    }

    @Test
    fun aRootWhoseWordsAreAllMetHasNoNewRanksToQueue() {
        val cards = (1..9).associateWith { card(it) }

        assertEquals(emptyList<Int>(), pageWith(cards).newRanks)
    }

    /** A card learned at day zero; a Review card due 30 days later is known. */
    private fun card(rank: Int, state: Int = FsrsState.Learning.value, lapses: Int = 0): WordCard =
        WordCard(
            rank = rank,
            stability = 10.0,
            difficulty = 5.0,
            due = if (state == FsrsState.Review.value) DAY_MILLIS * 30 else DAY_MILLIS,
            lastReview = 0L,
            reps = 3,
            lapses = lapses,
            state = state,
            step = 0,
            metAt = 0L,
            lastQuestionType = null,
        )

    private companion object {
        const val DAY_MILLIS = 86_400_000L
    }
}
