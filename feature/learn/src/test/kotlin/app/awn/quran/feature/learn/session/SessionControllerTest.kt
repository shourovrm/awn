package app.awn.quran.feature.learn.session

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.RootRepository
import app.awn.quran.core.data.RootWord
import app.awn.quran.core.data.Word
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.fakes.FakePackRepository
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import app.awn.quran.core.data.fakes.FakeRootRepository
import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.learn.course.CourseChoices
import app.awn.quran.feature.learn.course.CoursePlanner
import app.awn.quran.feature.learn.course.LearningArabic
import app.awn.quran.feature.learn.course.fixtureContent
import app.awn.quran.feature.learn.data.LearnDatabase
import app.awn.quran.feature.learn.data.StepItemKind
import app.awn.quran.feature.learn.data.StepOutcome
import app.awn.quran.feature.learn.progress.LearnClock
import app.awn.quran.feature.learn.words.FinishedStep
import app.awn.quran.feature.learn.words.WordCourseRepository
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SessionControllerTest {

    private var now = Instant.parse("2026-10-21T08:00:00Z")
    private lateinit var database: LearnDatabase
    private lateinit var repository: WordCourseRepository
    private lateinit var clock: LearnClock
    private lateinit var frequency: RoundTripFrequency
    private lateinit var dependencies: SessionDependencies

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room.inMemoryDatabaseBuilder(context, LearnDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        clock = LearnClock(now = { now }, zone = { ZoneOffset.UTC })
        frequency = RoundTripFrequency(formCount = 100)
        repository = WordCourseRepository(database, frequency = { frequency }, clock = clock)
        dependencies = sessionDependencies(roots = null)
    }

    /** The dependencies of a sitting; [roots] is the Word roots lookup, or null without one. */
    private fun sessionDependencies(roots: RootRepository?): SessionDependencies {
        val quranText =
            FakeQuranTextRepository(
                wordsByAyah =
                    (1..100)
                        .associate { rank ->
                            AyahRef(2, rank) to
                                (1..4).map { position ->
                                    Word(WordKey(2, rank, position), "w$position", null, null)
                                }
                        }
                        .toMutableMap(),
            )
        val infoSource = FakeInfoSource()
        val choices = CourseChoices(newWordsPerDay = 10, includeLetters = false)
        return SessionDependencies(
            repository = repository,
            factory = QuestionFactory(frequency, infoSource, Random(7)),
            content = fixtureContent(),
            frequency = frequency,
            infoSource = infoSource,
            arabic = LearningArabic(quranText, FakePackRepository()),
            planner = CoursePlanner(fixtureContent(), frequency),
            choices = choices,
            languageCode = "en",
            clock = clock,
            roots = roots,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun todayController() =
        SessionController(
            TodaySource(repository, dependencies.planner, dependencies.choices, dependencies.clock),
            dependencies,
            isOwnQuiz = false,
        )

    private fun quizController(items: List<ItemRef>) =
        SessionController(FixedSource(items), dependencies, isOwnQuiz = true)

    private fun SessionController.frame(): SessionFrame = checkNotNull(state.value.frame)

    private fun SessionController.newWordRank(): Int = (frame() as SessionFrame.NewWord).info.rank

    private suspend fun SessionController.answerRight() {
        val ask = frame() as SessionFrame.Ask
        answer(ask.question.correctIndex)
    }

    private suspend fun SessionController.answerWrong() {
        val ask = frame() as SessionFrame.Ask
        answer((ask.question.correctIndex + 1) % ask.question.options.size)
    }

    /** Knows every new word the sitting offers, which ends it once today's allowance is met. */
    private suspend fun SessionController.knowEveryNewWord() {
        repeat(20) {
            if (state.value.frame is SessionFrame.NewWord) knowNewWord()
        }
    }

    /** Nine words are met and known today, so the sitting has one new word and nothing else. */
    private suspend fun leaveOneNewWordForToday() {
        (91..99).forEach { repository.meetAsKnown(it, knownStep(it)) }
    }

    private fun lessonStep(lessonId: String) =
        FinishedStep(
            kind = StepKind.Lesson,
            itemKind = StepItemKind.LESSON,
            item = lessonId,
            questionType = null,
            outcome = StepOutcome.SEEN,
            millis = 0,
        )

    private fun knownStep(rank: Int) =
        FinishedStep(
            kind = StepKind.NewWord,
            itemKind = StepItemKind.WORD,
            item = rank.toString(),
            questionType = null,
            outcome = StepOutcome.CORRECT,
            millis = 0,
        )

    /**
     * Finishes the first grammar lesson the day before: new words may come today, and no lesson is
     * due today.
     */
    private suspend fun finishLessonOneYesterday() {
        val today = now
        now = today.minus(Duration.ofDays(1))
        repository.finishLesson("grammar-01", lessonStep("grammar-01"))
        now = today
    }

    @Test
    fun aWrongAnswerIsSavedAsForgottenBeforeAnyFurtherTap() = runBlocking {
        finishLessonOneYesterday()
        leaveOneNewWordForToday()
        val session = todayController()
        session.start()
        val rank = session.newWordRank()
        session.next()

        session.answerWrong()

        assertEquals(1, repository.snapshot().wordCards.getValue(rank).reps)
        val answer = session.frame() as SessionFrame.Answer
        assertNull(answer.ratingChoices)
        assertTrue(answer.returnsSoon)
    }

    @Test
    fun aRightAnswerSavesNothingUntilAGradeIsTapped() = runBlocking {
        finishLessonOneYesterday()
        leaveOneNewWordForToday()
        val session = todayController()
        session.start()
        val rank = session.newWordRank()
        session.next()
        session.answerRight()

        val choices = checkNotNull((session.frame() as SessionFrame.Answer).ratingChoices)
        assertEquals(FsrsRating.Good, choices.suggested)
        assertEquals(
            listOf(FsrsRating.Hard, FsrsRating.Good, FsrsRating.Easy),
            choices.waitByRating.keys.toList(),
        )
        assertEquals(0, repository.snapshot().wordCards.getValue(rank).reps)

        session.rate(FsrsRating.Again)
        assertEquals(0, repository.snapshot().wordCards.getValue(rank).reps)

        val dueIfHard = repository.previewWord(rank).getValue(FsrsRating.Hard)
        session.rate(FsrsRating.Hard)
        val card = repository.snapshot().wordCards.getValue(rank)
        assertEquals(1, card.reps)
        assertEquals(dueIfHard, card.due)
    }

    @Test
    fun aWrongAnswerOnANewWordBringsTheSameWordBackInTheSameSitting() = runBlocking {
        finishLessonOneYesterday()
        leaveOneNewWordForToday()
        val session = todayController()
        session.start()
        val rank = session.newWordRank()
        session.next()
        session.answerWrong()

        session.next()

        val ask = session.frame() as SessionFrame.Ask
        assertEquals(ItemRef.Word(rank), ask.question.subject)
    }

    @Test
    fun aNewWordIsAskedTwiceRightBeforeItIsReviewedByDate() = runBlocking {
        finishLessonOneYesterday()
        leaveOneNewWordForToday()
        val session = todayController()
        session.start()
        val rank = session.newWordRank()
        session.next()

        repeat(2) {
            val ask = session.frame() as SessionFrame.Ask
            assertEquals(ItemRef.Word(rank), ask.question.subject)
            session.answerRight()
            session.rate(FsrsRating.Good)
        }

        assertEquals(FsrsState.Review.value, repository.snapshot().wordCards.getValue(rank).state)
    }

    @Test
    fun aSittingLeftHalfWayContinuesWithWhatIsLeft() = runBlocking {
        finishLessonOneYesterday()
        repeat(3) { index -> repository.meetAsKnown(index + 1, knownStep(index + 1)) }
        now = now.plus(Duration.ofDays(30))
        val first = todayController()
        first.start()
        repeat(3) {
            first.answerRight()
            first.rate(FsrsRating.Good)
        }
        val waitingRank = first.newWordRank()

        val second = todayController()
        second.start()

        assertEquals(waitingRank, second.newWordRank())
    }

    @Test
    fun knowingANewWordSavesItAsKnownAndAsksNothingMoreAboutIt() = runBlocking {
        finishLessonOneYesterday()
        val session = todayController()
        session.start()
        val rank = session.newWordRank()

        session.knowNewWord()

        assertEquals(FsrsState.Review.value, repository.snapshot().wordCards.getValue(rank).state)
        assertTrue(session.frame() is SessionFrame.NewWord)
        assertTrue(session.newWordRank() != rank)
    }

    @Test
    fun aQuizTheUserStartedChangesNoCardAndOffersNoGrades() = runBlocking {
        repository.meet(5)
        val before = repository.snapshot().wordCards.getValue(5)
        val session = quizController(listOf(ItemRef.Word(5)))
        session.start()

        session.answerRight()

        assertNull((session.frame() as SessionFrame.Answer).ratingChoices)
        assertEquals(before, repository.snapshot().wordCards.getValue(5))
        session.next()
        assertTrue(session.frame() is SessionFrame.Finished)
    }

    @Test
    fun aWordWhoseQuestionCannotBeBuiltIsPassedOver() = runBlocking {
        finishLessonOneYesterday()
        // Rank 300 has no meaning installed, so it has no question.
        repository.meet(300)
        val session = todayController()

        session.start()
        assertTrue(session.frame() is SessionFrame.NewWord)
        session.knowEveryNewWord()

        assertTrue(session.frame() is SessionFrame.Finished)
    }

    @Test
    fun theNewWordScreenMarksEveryPlaceOfTheWordInTheShownAyahsAndCountsTheDay() = runBlocking {
        finishLessonOneYesterday()
        val session = todayController()
        session.start()

        val frame = session.frame() as SessionFrame.NewWord
        assertEquals(listOf(WordKey(2, frame.info.rank, 1)), frame.occurrences)
        assertEquals(FrameLabel.NewWord(number = 1, total = 10), frame.label)
    }

    @Test
    fun aLessonWithoutACheckIsFinishedAfterItsLastScreen() = runBlocking {
        val session = todayController()
        session.start()
        session.knowEveryNewWord()
        assertTrue(session.frame() is SessionFrame.Reading)

        session.next()

        assertTrue("grammar-01" in repository.snapshot().doneLessonIds)
        assertTrue(session.frame() is SessionFrame.Finished)
    }

    @Test
    fun aLessonWithACheckIsFinishedAndItsGrammarCardIsCreated() = runBlocking {
        // The rule comes after three sets of words: these two, and the ten words of today.
        now = now.minus(Duration.ofDays(1))
        (31..50).forEach { repository.meetAsKnown(it, knownStep(it)) }
        now = now.plus(Duration.ofDays(1))
        finishLessonOneYesterday()
        val session = todayController()
        session.start()
        session.knowEveryNewWord()
        assertTrue(session.frame() is SessionFrame.Reading)
        session.next()

        session.answerRight()
        session.rate(FsrsRating.Good)

        val snapshot = repository.snapshot()
        assertTrue("grammar-02" in snapshot.doneLessonIds)
        assertNotNull(snapshot.grammarCards["grammar-02"])
    }

    @Test
    fun theEndSummaryCountsWhatWasDoneAndNamesTheLastAyah() = runBlocking {
        finishLessonOneYesterday()
        val session = todayController()
        session.start()

        session.knowEveryNewWord()

        val summary = (session.frame() as SessionFrame.Finished).summary
        assertEquals(dependencies.choices.newWordsPerDay, summary.newWords)
        assertEquals(0, summary.wordsMetBefore)
        assertEquals(summary.newWords, summary.wordsMetAfter)
        assertEquals(0, summary.cameBack)
        assertNotNull(summary.lastAyah)
        assertEquals(4, summary.lastAyah!!.words.size)
    }

    @Test
    fun progressGrowsAsTheQuizIsAnswered() = runBlocking {
        val session = quizController(listOf(ItemRef.Word(1), ItemRef.Word(2)))
        session.start()
        assertEquals(0f, session.state.value.progress, 0f)

        session.answerRight()
        session.next()

        assertEquals(0.5f, session.state.value.progress, 0f)
        assertEquals(1, session.state.value.remaining)
    }

    /** Every form is one word of root 1; ranks 5 and 6 are known before the sitting. */
    private fun rootOfEveryWord(installed: Boolean = true): FakeRootRepository {
        val words = (1..100).map { WordKey(2, it, 1) }
        return FakeRootRepository(
            installed = installed,
            rootsByWord = words.associateWith { WordRoot(1, "ر ح م", 100) }.toMutableMap(),
            wordsByRoot = mutableMapOf(1 to words.map { RootWord(it, 10) }),
        )
    }

    @Test
    fun aNewWordNamesTheKnownWordsOfItsRoot() = runBlocking {
        finishLessonOneYesterday()
        repository.meetAsKnown(5, knownStep(5))
        repository.meetAsKnown(6, knownStep(6))
        dependencies = sessionDependencies(roots = rootOfEveryWord())
        val session = todayController()
        session.start()

        val frame = session.frame() as SessionFrame.NewWord
        assertEquals(listOf(WordKey(2, 5, 1), WordKey(2, 6, 1)), frame.sameRootWords)
    }

    @Test
    fun aNewWordNamesNoRootWordWhenThePackIsNotInstalled() = runBlocking {
        finishLessonOneYesterday()
        repository.meetAsKnown(5, knownStep(5))
        dependencies = sessionDependencies(roots = rootOfEveryWord(installed = false))
        val session = todayController()
        session.start()

        assertTrue((session.frame() as SessionFrame.NewWord).sameRootWords.isEmpty())
    }

    @Test
    fun aNewWordNamesNoRootWordWithoutTheRootLookup() = runBlocking {
        finishLessonOneYesterday()
        repository.meetAsKnown(5, knownStep(5))
        val session = todayController()
        session.start()

        assertTrue((session.frame() as SessionFrame.NewWord).sameRootWords.isEmpty())
    }
}
