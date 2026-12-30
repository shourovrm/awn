package app.awn.quran.feature.learn.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.LearnField
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.PathState
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.course.TrackUnit
import app.awn.quran.feature.learn.session.ItemRef
import app.awn.quran.feature.learn.session.QueueItem
import app.awn.quran.feature.learn.session.TodayQueue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The words of the home page: today's block, the track rows and the Tajweed lesson. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HomeTextTest {

    @get:Rule val composeRule = createComposeRule()

    private fun queue(newWords: Int, reviews: Int, lessonId: String?) =
        TodayQueue(
            lessonId = lessonId,
            repeating = emptyList(),
            reviews =
                List(reviews) {
                    QueueItem.Ask(ItemRef.Word(rank = 100 + it), dueMillis = 0, isRepeating = false)
                },
            newWords = (1..newWords).toList(),
        )

    private fun state(queue: TodayQueue, tracks: List<TrackSummary> = emptyList()) =
        HubState(
            queue = queue,
            minutes = 11,
            newWordsPerDay = 10,
            path = emptyList(),
            lessonTitles = emptyMap(),
            wordsMet = 20,
            wordsKnown = 0,
            coverage = 0.0,
            dueAyahs = 0,
            meanings = MeaningsState.Ready,
            tracks = tracks,
        )

    private fun show(state: HubState) {
        val actions =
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
        composeRule.setContent { AwnTheme(field = LearnField) { CourseHub(state, actions) } }
    }

    private fun summary(track: LearnTrack, doneCount: Int) =
        TrackSummary(track, doneCount, 18, null, opensAfterReadingPart = null)

    @Test
    fun todayNamesTheWordsAndThenTheRule() {
        show(state(queue(newWords = 10, reviews = 14, lessonId = "grammar-01")))

        composeRule.onNodeWithText("10 new words, 14 to revise").assertExists()
        composeRule.onNodeWithText("And one small rule. About 11 minutes").assertExists()
    }

    @Test
    fun todayWithOnlyRevisionNamesTheWords() {
        show(state(queue(newWords = 0, reviews = 14, lessonId = null)))

        composeRule.onNodeWithText("14 words to revise").assertExists()
        composeRule.onNodeWithText("About 11 minutes").assertExists()
    }

    @Test
    fun todayWithOnlyARuleSaysSo() {
        show(state(queue(newWords = 0, reviews = 0, lessonId = "grammar-01")))

        composeRule.onNodeWithText("One small rule").assertExists()
    }

    @Test
    fun theTrackRowsSayWhatWasMet() {
        show(
            state(
                TodayQueue.Empty,
                listOf(summary(LearnTrack.Words, 0), summary(LearnTrack.Grammar, 2)),
            ),
        )

        composeRule.onNodeWithText("20 words met, 2 rules").assertExists()
        composeRule.onNodeWithText("Grammar rules").assertExists()
        composeRule.onNodeWithText("Look up the rules you have met").assertExists()
    }

    @Test
    fun theGrammarRowInvitesALookUpBeforeAnyRule() {
        show(state(TodayQueue.Empty, listOf(summary(LearnTrack.Grammar, 0))))

        composeRule.onNodeWithText("Look up a rule").assertExists()
    }

    @Test
    fun aTajweedLessonShowsItsPlaceAndKeepsTheWordsBelow() {
        val unit = TrackUnit("tajweed-01", 1, "Where letters come from", PathState.Next)
        val lesson = NextLesson(LearnTrack.Tajweed, unit, trackLessonCount = 7, minutes = 4)

        show(state(queue(newWords = 10, reviews = 0, lessonId = null)).copy(nextLesson = lesson))

        composeRule.onNodeWithText("Tajweed, lesson 1 of 7").assertExists()
        composeRule.onNodeWithText("Words for today").assertExists()
        composeRule.onNodeWithText("10 new words").assertExists()
    }
}
