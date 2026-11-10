package app.awn.quran.feature.learn.session

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.feature.learn.course.CourseChoices
import app.awn.quran.feature.learn.course.CoursePlanner
import app.awn.quran.feature.learn.course.fixtureContent
import app.awn.quran.feature.learn.data.LearnDatabase
import app.awn.quran.feature.learn.data.StepItemKind
import app.awn.quran.feature.learn.data.StepOutcome
import app.awn.quran.feature.learn.progress.LearnClock
import app.awn.quran.feature.learn.words.FinishedStep
import app.awn.quran.feature.learn.words.WordCourseRepository
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SessionSourceTest {

    private val now = Instant.parse("2026-10-21T08:00:00Z")
    private lateinit var database: LearnDatabase
    private lateinit var repository: WordCourseRepository
    private lateinit var clock: LearnClock
    private lateinit var planner: CoursePlanner

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room.inMemoryDatabaseBuilder(context, LearnDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        clock = LearnClock(now = { now }, zone = { ZoneOffset.UTC })
        val frequency = RoundTripFrequency(formCount = 100)
        repository = WordCourseRepository(database, frequency = { frequency }, clock = clock)
        planner = CoursePlanner(fixtureContent(), frequency)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun todaySource() =
        TodaySource(
            repository,
            planner,
            CourseChoices(newWordsPerDay = 10, includeLetters = false),
            clock,
        )

    private fun lessonStep(lessonId: String) =
        FinishedStep(
            kind = StepKind.Lesson,
            itemKind = StepItemKind.LESSON,
            item = lessonId,
            questionType = null,
            outcome = StepOutcome.SEEN,
            millis = 0,
        )

    /** Both basics lessons are done today, so no lesson comes first and new words may come. */
    private suspend fun finishBasicsToday() {
        repository.finishLesson("basics-01", lessonStep("basics-01"))
        repository.finishLesson("basics-02", lessonStep("basics-02"))
    }

    private suspend fun SessionSource.nextItem(): ItemRef = (next() as QueueItem.Ask).item

    @Test
    fun aFixedSourceGivesEachItemOnceInOrder() = runBlocking {
        val source = FixedSource(listOf(ItemRef.Word(1), ItemRef.Word(2)))

        assertEquals(ItemRef.Word(1), source.nextItem())
        source.answered(ItemRef.Word(1))
        assertEquals(ItemRef.Word(2), source.nextItem())
        source.answered(ItemRef.Word(2))
        assertNull(source.next())
    }

    @Test
    fun aFixedSourceCountsTheItemOnScreenAsLeft() = runBlocking {
        val source = FixedSource(listOf(ItemRef.Word(1), ItemRef.Word(2)))

        source.nextItem()
        assertEquals(2, source.remaining())
        source.answered(ItemRef.Word(1))
        assertEquals(1, source.remaining())
    }

    @Test
    fun aFixedSourceNeverHasANewWord() = runBlocking {
        assertEquals(0, FixedSource(listOf(ItemRef.Word(1))).newWordsLeft())
    }

    @Test
    fun todayHasTheWholeNewWordAllowanceLeft() = runBlocking {
        finishBasicsToday()

        assertEquals(10, todaySource().newWordsLeft())
    }

    @Test
    fun anAnsweredItemIsNotShownAgainWhileAnotherIsLeft() = runBlocking {
        finishBasicsToday()
        repository.meet(1)
        repository.meet(2)
        val source = todaySource()

        val first = source.nextItem()
        source.answered(first)

        assertTrue(source.nextItem() != first)
    }

    @Test
    fun anAnsweredItemComesBackWhenItIsTheOnlyOneLeft() = runBlocking {
        finishBasicsToday()
        // Ten words use up today's new words; nine are known, so one question is left.
        repository.meet(1)
        (2..10).forEach { repository.meetAsKnown(it, lessonStep("unused")) }
        val source = todaySource()

        val only = source.nextItem()
        source.answered(only)

        assertEquals(only, source.nextItem())
    }

    @Test
    fun aWordRatedEasyLeavesTheQueueUntilItsDate() = runBlocking {
        finishBasicsToday()
        repository.meet(1)
        val source = todaySource()
        source.nextItem()
        repository.rateWord(
            1,
            FsrsRating.Easy,
            FinishedStep(StepKind.Review, StepItemKind.WORD, "1", null, StepOutcome.CORRECT, 0),
        )

        assertTrue(source.next() is QueueItem.NewWord)
    }
}
