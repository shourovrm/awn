package app.awn.quran.feature.learn.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.LearnField
import app.awn.quran.feature.learn.course.KnownLetters
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.PathState
import app.awn.quran.feature.learn.course.ReadingPart
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.course.TrackUnit
import app.awn.quran.feature.learn.session.FrameLabel
import app.awn.quran.feature.learn.session.IntervalLabel
import app.awn.quran.feature.learn.session.IntervalUnit
import app.awn.quran.feature.learn.session.ItemRef
import app.awn.quran.feature.learn.session.Question
import app.awn.quran.feature.learn.session.QuestionPrompt
import app.awn.quran.feature.learn.session.QuestionType
import app.awn.quran.feature.learn.session.QueueItem
import app.awn.quran.feature.learn.session.RatingChoices
import app.awn.quran.feature.learn.session.SessionFrame
import app.awn.quran.feature.learn.session.SessionState
import app.awn.quran.feature.learn.session.TodayQueue
import app.awn.quran.feature.learn.session.WordInfo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Compose tests run on Android 15: Espresso calls an InputManager method that Android 16 removed.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CourseRenderTest {

    @get:Rule val composeRule = createComposeRule()

    private val noHubActions =
        HubActions(
            onStart = {},
            onProgress = {},
            onWordList = {},
            onQuiz = {},
            onTrack = {},
            onReadingProgress = {},
            onReviseAyahs = {},
            onNewWordsPerDay = {},
            onSources = {},
            onDownloadMeanings = {},
            onLesson = {},
            onChangeChoices = {},
        )

    private fun hubState(queue: TodayQueue) =
        HubState(
            queue = queue,
            minutes = 10,
            newWordsPerDay = 10,
            path = emptyList(),
            lessonTitles = emptyMap(),
            wordsMet = 0,
            wordsKnown = 0,
            coverage = 0.0,
            dueAyahs = 0,
            meanings = MeaningsState.Ready,
            tracks = emptyList(),
        )

    @Test
    fun theHubShowsTodayAndStartsTheDay() {
        var starts = 0
        val queue =
            TodayQueue(
                lessonId = null,
                repeating = emptyList(),
                reviews =
                    List(3) {
                        QueueItem.Ask(
                            ItemRef.Word(rank = 100 + it),
                            dueMillis = 0,
                            isRepeating = false,
                        )
                    },
                newWords = (1..10).toList(),
            )

        composeRule.setContent {
            AwnTheme(field = LearnField) {
                CourseHub(hubState(queue), noHubActions.withStart { starts += 1 })
            }
        }
        composeRule.onNodeWithText("About 10 minutes").assertIsDisplayed()
        composeRule.onNodeWithText("Start").performClick()

        assertEquals(1, starts)
    }

    @Test
    fun theHubListsTheTracksAndOpensOne() {
        val opened = mutableListOf<LearnTrack>()
        val reading =
            TrackSummary(
                track = LearnTrack.Reading,
                doneCount = 1,
                unitCount = 8,
                next = TrackUnit("letters-02", 2, "Letter shapes", PathState.Next),
                opensAfterReadingPart = null,
            )
        val tajweed = TrackSummary(LearnTrack.Tajweed, 0, 12, null, opensAfterReadingPart = 7)

        composeRule.setContent {
            AwnTheme(field = LearnField) {
                CourseHub(
                    hubState(TodayQueue.Empty).copy(tracks = listOf(reading, tajweed)),
                    noHubActions.withTrack { opened += it },
                )
            }
        }
        composeRule.onNodeWithText("Lesson 2 of 8, Letter shapes").assertIsDisplayed()
        composeRule.onNodeWithText("Good to start after part 7 of Read Arabic").assertIsDisplayed()
        composeRule.onNodeWithText("Read Arabic").performClick()

        assertEquals(listOf(LearnTrack.Reading), opened)
    }

    @Test
    fun theHubOffersTheNextLetterLessonFirst() {
        val unit =
            TrackUnit(
                id = "letters-01-03",
                number = 3,
                title = "Dāl to zāy",
                state = PathState.Next,
                letters = listOf("د", "ذ"),
                part = ReadingPart(number = 1, title = "The letters", lessonCount = 10),
            )
        val state =
            hubState(TodayQueue.Empty)
                .copy(
                    nextLesson =
                        NextLesson(LearnTrack.Reading, unit, trackLessonCount = 10, minutes = 4),
                    letters = KnownLetters(listOf("ا", "ب", "د", "ذ"), setOf("ا", "ب")),
                )
        val started = mutableListOf<String>()

        composeRule.setContent {
            AwnTheme(field = LearnField) {
                CourseHub(
                    state,
                    HubActions(
                        onStart = {},
                        onProgress = {},
                        onWordList = {},
                        onQuiz = {},
                        onTrack = {},
                        onReadingProgress = {},
                        onReviseAyahs = {},
                        onNewWordsPerDay = {},
                        onSources = {},
                        onDownloadMeanings = {},
                        onLesson = {},
                        onChangeChoices = {},
                        onStartLesson = { started += it },
                    ),
                )
            }
        }
        composeRule.onNodeWithText("The letters, lesson 3 of 10").assertIsDisplayed()
        composeRule.onNodeWithText("Letters you know: 2 of 4").assertIsDisplayed()
        composeRule.onNodeWithText("Start").performClick()

        assertEquals(listOf("letters-01-03"), started)
    }

    @Test
    fun aNewWordFrameShowsItsMeaningAndAdvances() {
        var nexts = 0
        val info =
            WordInfo(
                rank = 1,
                representative = WordKey(1, 1, 2),
                meaning = "the name",
                letterCount = 4,
                ayahWordCount = 4,
            )
        val state =
            SessionState(
                frame = SessionFrame.NewWord(info, emptyList(), FrameLabel.NewWord(1, 10)),
                progress = 0f,
                remaining = 14,
            )

        composeRule.setContent {
            AwnTheme(field = LearnField) {
                SessionScreen(
                    state = state,
                    actions =
                        SessionActions(
                            onClose = {},
                            onNext = { nexts += 1 },
                            onAnswer = {},
                        ),
                )
            }
        }
        composeRule.onNodeWithText("the name").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()

        assertEquals(1, nexts)
    }

    @Test
    fun aWrongAnswerOffersNextAndSaysItComesBackWithoutGrades() {
        var nexts = 0
        showAnswer(
            answerFrame(ratingChoices = null, returnsSoon = true),
            onNext = { nexts += 1 },
        )

        composeRule.onNodeWithText("Comes back in a few minutes").assertIsDisplayed()
        composeRule.onNodeWithText("Good").assertDoesNotExist()
        composeRule.onNodeWithText("Next").performClick()

        assertEquals(1, nexts)
    }

    @Test
    fun aRightAnswerOffersTheGradesAndTappingOneRatesIt() {
        val rated = mutableListOf<FsrsRating>()
        showAnswer(
            answerFrame(ratingChoices = rightChoices(), returnsSoon = false),
            onRate = { rated += it },
        )

        composeRule.onNodeWithText("Next").assertDoesNotExist()
        composeRule.onNodeWithText("Easy").performClick()

        assertEquals(listOf(FsrsRating.Easy), rated)
    }

    private fun showAnswer(
        frame: SessionFrame.Answer,
        onNext: () -> Unit = {},
        onRate: (FsrsRating) -> Unit = {},
    ) {
        composeRule.setContent {
            AwnTheme(field = LearnField) {
                SessionScreen(
                    state = SessionState(frame = frame, progress = 1f, remaining = 0),
                    actions =
                        SessionActions(
                            onClose = {},
                            onNext = onNext,
                            onRate = onRate,
                            onAnswer = {},
                        ),
                )
            }
        }
    }

    private fun answerFrame(ratingChoices: RatingChoices?, returnsSoon: Boolean) =
        SessionFrame.Answer(
            question =
                Question(
                    type = QuestionType.Meaning,
                    subject = ItemRef.Word(rank = 1),
                    prompt = QuestionPrompt.Markup("Lord"),
                    options = listOf("Lord", "day"),
                    correctIndex = 0,
                    answerWord = null,
                ),
            chosenIndex = 1,
            ratingChoices = ratingChoices,
            returnsSoon = returnsSoon,
            label = FrameLabel.None,
        )

    private fun rightChoices() =
        RatingChoices(
            suggested = FsrsRating.Good,
            waitByRating =
                mapOf(
                    FsrsRating.Hard to IntervalLabel(2, IntervalUnit.Day),
                    FsrsRating.Good to IntervalLabel(4, IntervalUnit.Day),
                    FsrsRating.Easy to IntervalLabel(9, IntervalUnit.Day),
                ),
        )

    private fun HubActions.withTrack(onTrack: (LearnTrack) -> Unit) =
        HubActions(
            onStart = onStart,
            onProgress = onProgress,
            onWordList = onWordList,
            onQuiz = onQuiz,
            onTrack = onTrack,
            onReadingProgress = onReadingProgress,
            onReviseAyahs = onReviseAyahs,
            onNewWordsPerDay = onNewWordsPerDay,
            onSources = onSources,
            onDownloadMeanings = onDownloadMeanings,
            onLesson = onLesson,
            onChangeChoices = onChangeChoices,
        )

    private fun HubActions.withStart(onStart: () -> Unit) =
        HubActions(
            onStart = onStart,
            onProgress = onProgress,
            onWordList = onWordList,
            onQuiz = onQuiz,
            onTrack = onTrack,
            onReadingProgress = onReadingProgress,
            onReviseAyahs = onReviseAyahs,
            onNewWordsPerDay = onNewWordsPerDay,
            onSources = onSources,
            onDownloadMeanings = onDownloadMeanings,
            onLesson = onLesson,
            onChangeChoices = onChangeChoices,
        )
}
