package app.awn.quran.feature.learn.course

import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.learn.data.GrammarCardEntity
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
        val snapshot = snapshotOf(listOf(reviewCard(1, yesterday)))

        assertEquals(listOf<ItemRef>(ItemRef.Word(1)), queue(snapshot).reviews.map { it.item })
    }

    @Test
    fun aReviewDueTomorrowIsNotInTheReviews() {
        val snapshot = snapshotOf(listOf(reviewCard(1, tomorrow)))

        assertTrue(queue(snapshot).reviews.isEmpty())
    }

    @Test
    fun aReviewDueBeforeFourInTheMorningCountsForTheDayBefore() {
        // At 02:00 UTC the study day is still 20 October, so a review due at 03:00 on the 21st
        // belongs to 20 October and is due. A calendar day would leave it for tomorrow.
        val earlyNextMorning = Instant.parse("2026-10-21T03:00:00Z").toEpochMilli()
        val snapshot = snapshotOf(listOf(reviewCard(1, earlyNextMorning)))

        val queue = queue(snapshot, now = Instant.parse("2026-10-21T02:00:00Z"))

        assertEquals(listOf<ItemRef>(ItemRef.Word(1)), queue.reviews.map { it.item })
    }

    @Test
    fun reviewsAreCutToTheCapMinusTheReviewsDone() {
        val cards = (1..8).map { reviewCard(it, yesterday) }
        val snapshot = snapshotOf(cards)
        val fiveNewWords = choices.copy(newWordsPerDay = 5)

        val counts = TodayCounts(newWordsMet = 0, reviewsDone = 45, lessonsDone = 0)

        val queue = queue(snapshot, counts, fiveNewWords)

        assertEquals(5, queue.reviews.size)
    }

    @Test
    fun noNewWordsWhenDueReviewsExceedTheCap() {
        val fiveNewWords = choices.copy(newWordsPerDay = 5)
        val cards = (1..51).map { reviewCard(it, yesterday) }
        val snapshot = snapshotOf(cards)

        assertTrue(queue(snapshot, choices = fiveNewWords).newWords.isEmpty())
    }

    @Test
    fun newWordsStopAtTheDailyChoiceCountedFromWordsMetToday() {
        val snapshot = snapshotOf()
        val counts = TodayCounts(newWordsMet = 3, reviewsDone = 0, lessonsDone = 0)

        assertEquals((1..7).toList(), queue(snapshot, counts).newWords)
    }

    @Test
    fun extraNewWordsAddToTheDailyChoice() {
        val snapshot = snapshotOf()

        assertEquals((1..20).toList(), queue(snapshot, extraNewWords = 10).newWords)
    }

    @Test
    fun anUnavailableWordGivesItsPlaceToTheNextOne() {
        val snapshot = snapshotOf()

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
        val snapshot = snapshotOf(listOf(card))

        val repeating = queue(snapshot).repeating

        assertEquals(listOf<ItemRef>(ItemRef.Word(7)), repeating.map { it.item })
        assertTrue(repeating.single().isRepeating)
    }

    @Test
    fun aGrammarCardOfALessonTheContentNoLongerHoldsIsNotAsked() {
        val archived = grammarCard("grammar-03-pronoun-endings", yesterday)
        val current = grammarCard("grammar-01", yesterday)
        val cards = listOf(archived, current).associateBy { it.lessonId }
        val snapshot = snapshotOf().copy(grammarCards = cards)

        val reviews = queue(snapshot).reviews.map { it.item }

        assertEquals(listOf<ItemRef>(ItemRef.Grammar("grammar-01")), reviews)
    }

    private fun grammarCard(lessonId: String, due: Long) =
        GrammarCardEntity(
            lessonId = lessonId,
            stability = 5.0,
            difficulty = 5.0,
            due = due,
            lastReview = due,
            reps = 1,
            lapses = 0,
            state = reviewState,
            step = 0,
        )

    @Test
    fun noLessonWhenOneWasDoneToday() {
        val counts = TodayCounts(newWordsMet = 0, reviewsDone = 0, lessonsDone = 1)

        assertNull(queue(snapshotOf(), counts).lessonId)
    }

    @Test
    fun twentyNewWordsADayBringTwoRules() {
        val twentyWords = choices.copy(newWordsPerDay = 20)
        val afterOneRule = TodayCounts(newWordsMet = 0, reviewsDone = 0, lessonsDone = 1)
        val afterTwoRules = TodayCounts(newWordsMet = 0, reviewsDone = 0, lessonsDone = 2)

        assertEquals("grammar-01", queue(snapshotOf(), afterOneRule, twentyWords).lessonId)
        assertNull(queue(snapshotOf(), afterTwoRules, twentyWords).lessonId)
    }

    @Test
    fun todaysNewWordsCountTowardsTheSetsARuleNeeds() {
        val doneOne = setOf("grammar-01")

        // Rule two comes after three sets, and ten of its words come today.
        assertNull(queue(snapshotOf(metWords(19), doneLessons = doneOne)).lessonId)
        assertEquals(
            "grammar-02",
            queue(snapshotOf(metWords(20), doneLessons = doneOne)).lessonId,
        )
    }

    @Test
    fun grammarLessonOneIsOfferedOnDayOne() {
        assertEquals("grammar-01", queue(snapshotOf()).lessonId)
    }

    @Test
    fun grammarLessonTwoIsNotOfferedBeforeLessonOneEvenWhenItsWordsAreMet() {
        val snapshot = snapshotOf(metWords(25))

        assertEquals("grammar-01", queue(snapshot).lessonId)
    }

    @Test
    fun grammarLessonTwoIsOfferedOnceLessonOneIsDoneAndItsWordsAreMet() {
        val snapshot = snapshotOf(metWords(25), doneLessons = setOf("grammar-01"))

        assertEquals("grammar-02", queue(snapshot).lessonId)
    }

    @Test
    fun grammarLessonTwoWaitsForItsWordsAfterLessonOneIsDone() {
        val snapshot = snapshotOf(doneLessons = setOf("grammar-01"))

        assertNull(queue(snapshot).lessonId)
    }

    @Test
    fun newWordsStartAtOnceWhenTheLettersAreNotChosen() {
        assertEquals((1..10).toList(), queue(snapshotOf()).newWords)
    }

    @Test
    fun wordsAndGrammarWaitForReadingWhenTheLettersAreChosen() {
        val withLetters = choices.copy(includeLetters = true)

        assertTrue(queue(snapshotOf(), choices = withLetters).isEmpty)
        val afterReading = snapshotOf(doneLessons = setOf("letters-02"))
        assertEquals((1..10).toList(), queue(afterReading, choices = withLetters).newWords)
        assertEquals("grammar-01", queue(afterReading, choices = withLetters).lessonId)
    }

    @Test
    fun someoneWhoHasMetAWordGoesOnWithWordsBeforeReadingIsDone() {
        val withLetters = choices.copy(includeLetters = true)

        assertTrue(queue(snapshotOf(metWords(1)), choices = withLetters).newWords.isNotEmpty())
    }
}
