package app.awn.quran.feature.learn.words

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.learn.data.LearnDatabase
import app.awn.quran.feature.learn.data.StepItemKind
import app.awn.quran.feature.learn.data.StepOutcome
import app.awn.quran.feature.learn.progress.LearnClock
import app.awn.quran.feature.learn.session.StepKind
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** How the word course records answers: the cards, the due times and the counts of a day. */
@RunWith(RobolectricTestRunner::class)
class WordCourseRepositoryTest {

    private val rank = 7
    private val minuteMillis = 60_000L
    private val dayMillis = 86_400_000L
    private var now = Instant.parse("2026-10-21T08:00:00Z")
    private lateinit var database: LearnDatabase
    private lateinit var repository: WordCourseRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room.inMemoryDatabaseBuilder(context, LearnDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        val clock = LearnClock(now = { now }, zone = { ZoneOffset.UTC })
        repository = WordCourseRepository(database, clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun step(
        kind: StepKind,
        millis: Long = 1_000,
        isOwnQuiz: Boolean = false,
    ) =
        FinishedStep(
            kind = kind,
            itemKind = StepItemKind.WORD,
            item = rank.toString(),
            questionType = null,
            outcome = StepOutcome.CORRECT,
            millis = millis,
            isOwnQuiz = isOwnQuiz,
        )

    private suspend fun card() = checkNotNull(database.wordDao().findWordCard(rank))

    @Test
    fun aNewWordAnsweredGoodTwiceWithinMinutesEndsInReviewWithALongWait() = runBlocking {
        repository.meet(rank)
        repository.rateWord(rank, FsrsRating.Good, step(StepKind.NewWord))
        now = now.plusMillis(10 * minuteMillis)

        repository.rateWord(rank, FsrsRating.Good, step(StepKind.Learning))

        assertEquals(FsrsState.Review.value, card().state)
        assertTrue(card().due - now.toEpochMilli() >= dayMillis)
    }

    @Test
    fun anAgainOnAReviewCardWaitsTenMinutesAndAddsALapse() = runBlocking {
        repository.meet(rank)
        repository.rateWord(rank, FsrsRating.Good, step(StepKind.NewWord))
        now = now.plusMillis(10 * minuteMillis)
        repository.rateWord(rank, FsrsRating.Good, step(StepKind.Learning))
        now = Instant.ofEpochMilli(card().due)

        repository.rateWord(rank, FsrsRating.Again, step(StepKind.Review))

        assertEquals(FsrsState.Relearning.value, card().state)
        assertEquals(now.toEpochMilli() + 10 * minuteMillis, card().due)
        assertEquals(1, card().lapses)
    }

    @Test
    fun todayCountsLeavesOutOwnQuizRowsAndRowsBeforeFourInTheMorning() = runBlocking {
        now = Instant.parse("2026-10-21T03:00:00Z")
        repository.logStep(step(StepKind.Review))
        now = Instant.parse("2026-10-21T06:00:00Z")
        repository.logStep(step(StepKind.Review, isOwnQuiz = true))
        repository.logStep(step(StepKind.Review))

        assertEquals(1, repository.todayCounts().reviewsDone)
    }

    @Test
    fun meetAsKnownLeavesAReviewCardThatIsNotYetKnown() = runBlocking {
        repository.meetAsKnown(rank, step(StepKind.NewWord))

        assertEquals(FsrsState.Review.value, card().state)
        assertFalse(WordProgress.isKnown(card()))
    }

    @Test
    fun paceLeavesOutOwnQuizTimings() = runBlocking {
        repeat(5) { repository.logStep(step(StepKind.Review, millis = 10_000)) }
        repeat(5) { repository.logStep(step(StepKind.Review, millis = 100_000, isOwnQuiz = true)) }

        assertEquals(10.0, repository.pace().secondsPerReview, 0.001)
    }
}
