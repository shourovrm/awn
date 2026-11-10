package app.awn.quran.feature.learn.session

import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.core.data.fsrs.FsrsScheduler
import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.learn.course.CourseChoices
import app.awn.quran.feature.learn.course.CoursePlanner
import app.awn.quran.feature.learn.course.TodayCounts
import app.awn.quran.feature.learn.course.fixtureContent
import app.awn.quran.feature.learn.course.wordCard
import app.awn.quran.feature.learn.data.WordCardEntity
import app.awn.quran.feature.learn.words.CourseSnapshot
import app.awn.quran.feature.learn.words.WordProgress
import app.awn.quran.feature.learn.words.toFsrsCard
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Compares desired retentions of the word scheduler over 90 days, to choose the number recorded in
 * docs/decisions/learn.md. Each simulated day is planned by the real [CoursePlanner]. A simulated
 * user answers each item that repeats or is due with the probability FSRS predicts, and the first
 * answer about a new word with [FIRST_ANSWER_SUCCESS].
 */
@RunWith(RobolectricTestRunner::class)
class RetentionSimulationTest {

    private data class Outcome(
        val desiredRetention: Double,
        val wordsMet: Int,
        val wordsKnown: Int,
        val reviewsDone: Int,
        val lapses: Int,
        val dueAtEnd: Int,
    ) {
        val answeredCorrectly: Double
            get() = if (reviewsDone == 0) 1.0 else 1.0 - lapses.toDouble() / reviewsDone
    }

    private val planner = CoursePlanner(fixtureContent(), FakeFrequency(formCount = FORMS))

    private fun simulate(desiredRetention: Double, days: Int, seed: Int): Outcome {
        val scheduler = FsrsScheduler(desiredRetention = desiredRetention)
        val random = Random(seed)
        val cards = mutableMapOf<Int, WordCardEntity>()
        var reviewsDone = 0
        var lapses = 0
        for (day in 0 until days) {
            val now = Instant.ofEpochMilli(day * DAY_MILLIS + MORNING_MILLIS)
            val queue = planDay(cards, now)
            for (ask in queue.repeating + queue.reviews) {
                val rank = (ask.item as ItemRef.Word).rank
                val card = cards.getValue(rank)
                val chance = scheduler.getCardRetrievability(card.toFsrsCard(), now.toEpochMilli())
                val recalled = random.nextDouble() < chance
                reviewsDone++
                if (!recalled) lapses++
                cards[rank] = answer(card, rating(recalled), scheduler, now)
            }
            for (rank in queue.newWords) {
                val recalled = random.nextDouble() < FIRST_ANSWER_SUCCESS
                val newCard = wordCard(rank, due = now.toEpochMilli())
                cards[rank] = answer(newCard, rating(recalled), scheduler, now)
            }
        }
        val end = days * DAY_MILLIS
        return Outcome(
            desiredRetention = desiredRetention,
            wordsMet = cards.size,
            wordsKnown = cards.values.count(WordProgress::isKnown),
            reviewsDone = reviewsDone,
            lapses = lapses,
            dueAtEnd = cards.values.count { it.due <= end },
        )
    }

    private fun planDay(cards: Map<Int, WordCardEntity>, now: Instant): TodayQueue {
        val snapshot =
            CourseSnapshot(
                wordCards = cards,
                queuedRanks = emptyList(),
                grammarCards = emptyMap(),
                doneLessonIds = ALL_LESSONS_DONE,
                sets = emptyMap(),
            )
        val counts = TodayCounts(newWordsMet = 0, reviewsDone = 0, lessonsDone = 0)
        return planner.queue(snapshot, counts, CHOICES, now.atZone(ZoneOffset.UTC))
    }

    /** The card after [rating] at [now], written the way the repository writes it. */
    private fun answer(
        card: WordCardEntity,
        rating: FsrsRating,
        scheduler: FsrsScheduler,
        now: Instant,
    ): WordCardEntity {
        val nowMillis = now.toEpochMilli()
        val after = scheduler.reviewCard(card.toFsrsCard(), rating, nowMillis)
        val forgotten = card.state == FsrsState.Review.value && rating == FsrsRating.Again
        return card.copy(
            stability = after.stability,
            difficulty = after.difficulty,
            due = after.dueMillis,
            lastReview = nowMillis,
            reps = card.reps + 1,
            lapses = card.lapses + if (forgotten) 1 else 0,
            state = after.state.value,
            step = after.step,
        )
    }

    private fun rating(recalled: Boolean) = if (recalled) FsrsRating.Good else FsrsRating.Again

    @Test
    fun theChosenRetentionKeepsAnswersReliableWithLessWorkThanTheDefault() {
        val retentions = listOf(0.80, 0.85, 0.90, 0.95)
        val outcomes = retentions.associateWith { retention ->
            (1..SEEDS).map { simulate(retention, DAYS, seed = it) }
        }
        println(
            "desired  met  known  reviews  correct  due-at-end  (mean of $SEEDS runs, $DAYS days)",
        )
        outcomes.forEach { (retention, runs) ->
            println(
                "%.2f  %5.0f  %5.0f  %7.0f  %6.1f%%  %9.0f"
                    .format(
                        retention,
                        runs.map { it.wordsMet }.average(),
                        runs.map { it.wordsKnown }.average(),
                        runs.map { it.reviewsDone }.average(),
                        runs.map { it.answeredCorrectly }.average() * 100,
                        runs.map { it.dueAtEnd }.average(),
                    ),
            )
        }

        val chosen = outcomes.getValue(CHOSEN_RETENTION)
        val defaultRetention = outcomes.getValue(0.90)
        // Fewer reviews per known word than at 0.90: the gentler setting costs less time.
        fun reviewsPerKnown(runs: List<Outcome>) =
            runs.sumOf { it.reviewsDone }.toDouble() / runs.sumOf { it.wordsKnown }
        assertTrue(reviewsPerKnown(chosen) < reviewsPerKnown(defaultRetention))
        // Reviews are still answered right most of the time.
        assertTrue(chosen.map { it.answeredCorrectly }.average() >= 0.80)
    }

    @Test
    fun theSameSeedGivesTheSameOutcome() {
        assertEquals(simulate(0.85, 30, seed = 3), simulate(0.85, 30, seed = 3))
    }

    private companion object {
        const val CHOSEN_RETENTION = 0.85
        const val DAYS = 90
        const val SEEDS = 5
        const val FORMS = 5000
        const val FIRST_ANSWER_SUCCESS = 0.9
        const val DAY_MILLIS = 86_400_000L
        const val MORNING_MILLIS = 8 * 3_600_000L
        val CHOICES = CourseChoices(newWordsPerDay = 10, includeLetters = false)
        val ALL_LESSONS_DONE = setOf("basics-01", "basics-02", "letters-02", "grammar-03")
    }
}
