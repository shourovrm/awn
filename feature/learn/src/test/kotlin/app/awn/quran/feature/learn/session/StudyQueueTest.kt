package app.awn.quran.feature.learn.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudyQueueTest {

    private val now = 1_000_000L
    private val past = now - 1L
    private val future = now + 60_000L

    private fun repeating(rank: Int, due: Long) =
        QueueItem.Ask(ItemRef.Word(rank), due, isRepeating = true)

    private fun review(rank: Int, due: Long = past) =
        QueueItem.Ask(ItemRef.Word(rank), due, isRepeating = false)

    private fun queue(
        lessonId: String? = null,
        repeating: List<QueueItem.Ask> = emptyList(),
        reviews: List<QueueItem.Ask> = emptyList(),
        newWords: List<Int> = emptyList(),
    ) = TodayQueue(lessonId, repeating, reviews, newWords)

    private fun next(
        queue: TodayQueue,
        reviewsSinceNewWord: Int = 0,
        justAnswered: ItemRef? = null,
    ) = StudyQueue.next(queue, now, reviewsSinceNewWord, justAnswered)

    @Test
    fun theLessonComesAfterTheNewWordsItExplains() {
        val withNewWord = queue(lessonId = "grammar-01", newWords = listOf(1))
        val wordsDone = queue(lessonId = "grammar-01", reviews = listOf(review(2)))

        assertEquals(QueueItem.NewWord(1), next(withNewWord))
        assertEquals(QueueItem.Lesson("grammar-01"), next(wordsDone))
    }

    @Test
    fun aRepeatingItemWhoseTimeHasComeComesBeforeTheLesson() {
        val queue = queue(lessonId = "grammar-01", repeating = listOf(repeating(1, past)))

        assertEquals(repeating(1, past), next(queue))
    }

    @Test
    fun aRepeatingItemWhoseTimeHasComeComesBeforeAReview() {
        val queue = queue(repeating = listOf(repeating(1, past)), reviews = listOf(review(2)))

        assertEquals(repeating(1, past), next(queue))
    }

    @Test
    fun aRepeatingItemNotYetDueWaitsForTheReviews() {
        val queue = queue(repeating = listOf(repeating(1, future)), reviews = listOf(review(2)))

        assertEquals(review(2), next(queue))
    }

    @Test
    fun theItemJustAnsweredIsSkippedWhileAnotherItemIsLeft() {
        val answered = ItemRef.Word(1)
        val queue = queue(repeating = listOf(repeating(1, past)), reviews = listOf(review(2)))

        assertEquals(review(2), next(queue, justAnswered = answered))
    }

    @Test
    fun theItemJustAnsweredIsReturnedWhenItIsTheOnlyOneLeft() {
        val answered = ItemRef.Word(1)
        val queue = queue(repeating = listOf(repeating(1, past)))

        assertEquals(repeating(1, past), next(queue, justAnswered = answered))
    }

    @Test
    fun aNewWordComesAfterExactlyThreeReviews() {
        val queue = queue(reviews = listOf(review(2), review(3)), newWords = listOf(9))

        assertEquals(review(2), next(queue, reviewsSinceNewWord = 2))
        assertEquals(QueueItem.NewWord(9), next(queue, reviewsSinceNewWord = 3))
    }

    @Test
    fun aNewWordComesWhenNoReviewsAreLeft() {
        val queue = queue(newWords = listOf(9))

        assertEquals(QueueItem.NewWord(9), next(queue, reviewsSinceNewWord = 0))
    }

    @Test
    fun theOldestReviewComesFirst() {
        val queue = queue(reviews = listOf(review(2, due = past - 5), review(3, due = past)))

        assertEquals(review(2, due = past - 5), next(queue))
    }

    @Test
    fun theEarliestRepeatingItemComesEvenBeforeItsTime() {
        val queue = queue(repeating = listOf(repeating(1, future), repeating(2, future + 1)))

        assertEquals(repeating(1, future), next(queue))
    }

    @Test
    fun anEmptyQueueGivesNothing() {
        assertNull(next(TodayQueue.Empty))
    }
}
