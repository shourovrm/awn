package app.awn.quran.feature.learn.course

import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.learn.session.FakeFrequency
import app.awn.quran.feature.learn.session.ItemRef
import app.awn.quran.feature.learn.words.CourseSnapshot
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CoursePlannerTest {

    private val now = Instant.parse("2026-10-21T08:00:00Z")
    private val yesterday = Instant.parse("2026-10-20T12:00:00Z").toEpochMilli()
    private val tomorrow = Instant.parse("2026-10-22T12:00:00Z").toEpochMilli()
    private val reviewState = FsrsState.Review.value
    private val startLessonDone = setOf("basics-01")
    private val choices = CourseChoices(newWordsPerDay = 10, includeLetters = false)
    private val planner = CoursePlanner(fixtureContent(), FakeFrequency(formCount = 100))

    private fun queue(
        snapshot: CourseSnapshot,
        counts: TodayCounts = TodayCounts(0, 0, 0),
        choices: CourseChoices = this.choices,
        now: Instant = this.now,
        extraNewWords: Int = 0,
    ) =
        planner.queue(
            snapshot,
            counts,
            choices,
            now.atZone(ZoneOffset.UTC),
            SittingChanges(extraNewWords),
        )

    private fun queueWithout(snapshot: CourseSnapshot, unavailable: ItemRef) =
        planner.queue(
            snapshot,
            TodayCounts(0, 0, 0),
            choices,
            now.atZone(ZoneOffset.UTC),
            SittingChanges(unavailable = setOf(unavailable)),
        )

    private fun reviewCard(rank: Int, due: Long) =
        wordCard(rank, due = due, stability = 5.0, state = reviewState)

    private fun metWords(count: Int) =
        (1..count).map { wordCard(it, due = Long.MAX_VALUE, state = reviewState) }

    @Test
    fun aReviewDueYesterdayIsInTheReviews() {
        val snapshot = snapshotOf(listOf(reviewCard(1, yesterday)), doneLessons = startLessonDone)

        assertEquals(listOf<ItemRef>(ItemRef.Word(1)), queue(snapshot).reviews.map { it.item })
    }

    @Test
    fun aReviewDueTomorrowIsNotInTheReviews() {
        val snapshot = snapshotOf(listOf(reviewCard(1, tomorrow)), doneLessons = startLessonDone)

        assertTrue(queue(snapshot).reviews.isEmpty())
    }

    @Test
    fun aReviewDueBeforeFourInTheMorningCountsForTheDayBefore() {
        // At 02:00 UTC the study day is still 20 October, so a review due at 03:00 on the 21st
        // belongs to 20 October and is due. A calendar day would leave it for tomorrow.
        val earlyNextMorning = Instant.parse("2026-10-21T03:00:00Z").toEpochMilli()
        val snapshot =
            snapshotOf(listOf(reviewCard(1, earlyNextMorning)), doneLessons = startLessonDone)

        val queue = queue(snapshot, now = Instant.parse("2026-10-21T02:00:00Z"))

        assertEquals(listOf<ItemRef>(ItemRef.Word(1)), queue.reviews.map { it.item })
    }

    @Test
    fun reviewsAreCutToTheCapMinusTheReviewsDone() {
        val cards = (1..8).map { reviewCard(it, yesterday) }
        val snapshot = snapshotOf(cards, doneLessons = startLessonDone)
        val fiveNewWords = choices.copy(newWordsPerDay = 5)

        val counts = TodayCounts(newWordsMet = 0, reviewsDone = 45, lessonsDone = 0)

        val queue = queue(snapshot, counts, fiveNewWords)

        assertEquals(5, queue.reviews.size)
    }

    @Test
    fun noNewWordsWhenDueReviewsExceedTheCap() {
        val fiveNewWords = choices.copy(newWordsPerDay = 5)
        val cards = (1..51).map { reviewCard(it, yesterday) }
        val snapshot = snapshotOf(cards, doneLessons = startLessonDone)

        assertTrue(queue(snapshot, choices = fiveNewWords).newWords.isEmpty())
    }

    @Test
    fun newWordsStopAtTheDailyChoiceCountedFromWordsMetToday() {
        val snapshot = snapshotOf(doneLessons = startLessonDone)
        val counts = TodayCounts(newWordsMet = 3, reviewsDone = 0, lessonsDone = 0)

        assertEquals((1..7).toList(), queue(snapshot, counts).newWords)
    }

    @Test
    fun extraNewWordsAddToTheDailyChoice() {
        val snapshot = snapshotOf(doneLessons = startLessonDone)

        assertEquals((1..20).toList(), queue(snapshot, extraNewWords = 10).newWords)
    }

    @Test
    fun anUnavailableWordGivesItsPlaceToTheNextOne() {
        val snapshot = snapshotOf(doneLessons = startLessonDone)

        val newWords = queueWithout(snapshot, ItemRef.Word(2)).newWords

        assertEquals(listOf(1, 3, 4), newWords.take(3))
        assertEquals(10, newWords.size)
    }

    @Test
    fun anUnavailableReviewIsLeftOut() {
        val snapshot = snapshotOf(listOf(reviewCard(1, yesterday), reviewCard(2, yesterday)))

        val reviews = queueWithout(snapshot, ItemRef.Word(1)).reviews

        assertEquals(listOf(ItemRef.Word(2)), reviews.map { it.item })
    }

    @Test
    fun aMetWordNotYetRatedIsRepeating() {
        val card = wordCard(7, due = Long.MAX_VALUE)
        val snapshot = snapshotOf(listOf(card), doneLessons = startLessonDone)

        val repeating = queue(snapshot).repeating

        assertEquals(listOf<ItemRef>(ItemRef.Word(7)), repeating.map { it.item })
        assertTrue(repeating.single().isRepeating)
    }

    @Test
    fun noLessonWhenOneWasDoneToday() {
        val counts = TodayCounts(newWordsMet = 0, reviewsDone = 0, lessonsDone = 1)

        assertNull(queue(snapshotOf(), counts).lessonId)
    }

    @Test
    fun aStartLessonComesBeforeAGrammarLesson() {
        val snapshot = snapshotOf(metWords(25))

        assertEquals("basics-01", queue(snapshot).lessonId)
    }

    @Test
    fun aGrammarLessonWaitsForItsWordsWhenTheStartLessonsAreDone() {
        val snapshot = snapshotOf(metWords(25), doneLessons = setOf("basics-01", "basics-02"))

        assertEquals("grammar-03", queue(snapshot).lessonId)
    }

    @Test
    fun noNewWordsBeforeAStartLessonIsFinished() {
        assertTrue(queue(snapshotOf()).newWords.isEmpty())
    }
}
