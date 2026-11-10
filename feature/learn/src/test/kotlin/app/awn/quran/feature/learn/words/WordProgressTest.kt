package app.awn.quran.feature.learn.words

import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.learn.course.wordCard
import app.awn.quran.feature.learn.data.WordCardEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordProgressTest {

    private val millisPerDay = 86_400_000L

    /** A card last reviewed at time 0 and due [intervalDays] later. */
    private fun card(
        intervalDays: Int,
        state: Int = FsrsState.Review.value,
        lapses: Int = 0,
    ): WordCardEntity =
        wordCard(1, due = intervalDays * millisPerDay, state = state, lapses = lapses)
            .copy(lastReview = 0L)

    @Test
    fun aWordIsKnownAtExactly21Days() {
        assertTrue(WordProgress.isKnown(card(21)))
    }

    @Test
    fun aWordIsNotKnownAt20Days() {
        assertFalse(WordProgress.isKnown(card(20)))
    }

    @Test
    fun aWordInTheLearningStateIsNeverKnown() {
        assertFalse(WordProgress.isKnown(card(30, state = FsrsState.Learning.value)))
    }

    @Test
    fun aWordForgottenThreeTimesIsWeak() {
        assertTrue(WordProgress.isWeak(card(5, lapses = 3)))
    }

    @Test
    fun aKnownWordForgottenThreeTimesIsNotWeak() {
        assertFalse(WordProgress.isWeak(card(21, lapses = 3)))
    }
}
