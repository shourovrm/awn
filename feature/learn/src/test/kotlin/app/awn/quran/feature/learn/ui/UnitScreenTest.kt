package app.awn.quran.feature.learn.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.LearnField
import app.awn.quran.feature.learn.course.CourseContentReader
import app.awn.quran.feature.learn.course.CourseLesson
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.PathState
import app.awn.quran.feature.learn.course.QuizQuestion
import app.awn.quran.feature.learn.course.TrackUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UnitScreenTest {

    @get:Rule val composeRule = createComposeRule()

    private val lesson: CourseLesson =
        CourseContentReader.parse(
                """{"formatVersion":1,"references":[],"lessons":[{"id":"letters-01",
            "course":"letters","order":1,"afterSet":null,"licence":"x","reviewed":false,
            "languages":{"en":{"title":"All 29 letters","screens":[
            {"kind":"screen","title":"The Arabic letters","blocks":[
              {"type":"paragraph","text":"Arabic has 29 letters."}]},
            {"kind":"check","title":"C","check":{"question":"Which side?",
              "options":["Left","Right"],"answer":1}},
            {"kind":"answer","title":"The right edge","blocks":[]}]}}}]}""",
            )
            .lessons
            .single()

    private val next = TrackUnit("letters-02", 2, "Letter shapes", PathState.Next)

    private fun showUnit(finished: MutableList<Int>, opened: MutableList<TrackUnit>) {
        composeRule.setContent {
            AwnTheme(field = LearnField) {
                UnitScreen(
                    lesson = lesson,
                    languageCode = "en",
                    place = UnitPlace(LearnTrack.Reading, number = 1, next = next),
                    actions =
                        UnitActions(
                            onBack = {},
                            onFinished = { finished += it.rightCount(lesson.text("en").checks) },
                            onNextUnit = { opened += it },
                        ),
                )
            }
        }
    }

    @Test
    fun aUnitWithAnUnansweredCheckIsNotFinishedOnItsClosingPage() {
        val finished = mutableListOf<Int>()
        showUnit(finished, mutableListOf())

        composeRule.onNodeWithContentDescription("Page 3").performClick()
        composeRule.onNodeWithText("Not finished yet").assertIsDisplayed()
        composeRule.onNodeWithText("Checks not answered: 1").assertIsDisplayed()
        assertTrue(finished.isEmpty())

        composeRule.onNodeWithTag(UNIT_CHECK_LEFT_TAG).performClick()
        composeRule.onNodeWithText("Right").performClick()
        composeRule.onNodeWithContentDescription("Page 3").performClick()
        composeRule.onNodeWithText("Finished lesson 1").assertIsDisplayed()

        assertEquals(listOf(1), finished)
    }

    @Test
    fun aUnitStartedAgainAsksItsChecksAgainAndCanBeFinishedOnceMore() {
        val finished = mutableListOf<Int>()
        showUnit(finished, mutableListOf())
        composeRule.onNodeWithContentDescription("Page 2").performClick()
        composeRule.onNodeWithText("Right").performClick()
        composeRule.onNodeWithContentDescription("Page 3").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Lesson options").performClick()
        composeRule.onNodeWithText("Start again").performClick()
        composeRule.onNodeWithText("The Arabic letters").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Page 3").performClick()
        composeRule.onNodeWithText("Not finished yet").assertIsDisplayed()
        composeRule.onNodeWithTag(UNIT_CHECK_LEFT_TAG).performClick()
        composeRule.onNodeWithText("Left").performClick()
        composeRule.onNodeWithContentDescription("Page 3").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(1, 0), finished)
    }

    @Test
    fun aUnitShowsOnePageAtATimeAndCountsTheRightAnswers() {
        val finished = mutableListOf<Int>()
        val opened = mutableListOf<TrackUnit>()
        showUnit(finished, opened)

        composeRule.onNodeWithText("The Arabic letters").assertIsDisplayed()
        composeRule.onNodeWithText("1 of 3").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Page 2").performClick()
        composeRule.onNodeWithText("Right").performClick()
        composeRule.onNodeWithText("The right edge").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Page 3").performClick()
        composeRule.onNodeWithText("Finished lesson 1").assertIsDisplayed()
        composeRule.onNodeWithText("Right: 1 of 1").assertIsDisplayed()
        composeRule.onNodeWithTag(UNIT_NEXT_TAG).performClick()

        assertEquals(listOf(1), finished)
        assertEquals(listOf(next), opened)
    }

    private val lessonWithPractice: CourseLesson =
        CourseContentReader.parse(
                """{"formatVersion":1,"references":[],"lessons":[{"id":"letters-01",
            "course":"letters","order":1,"afterSet":null,"licence":"x","reviewed":false,
            "languages":{"en":{"title":"All 29 letters","screens":[
            {"kind":"screen","title":"The Arabic letters","blocks":[
              {"type":"paragraph","text":"Arabic has 29 letters."}]},
            {"kind":"practice","title":"P1","check":{"question":"Which one did you hear?",
              "options":["[[سَ]]","[[صَ]]"],"answer":1,"clip":"qaida-01/014","explain":"The heavy s."}}
            ]}}}]}""",
            )
            .lessons
            .single()

    private fun showDonePageOf(unit: CourseLesson) {
        composeRule.setContent {
            AwnTheme(field = LearnField) {
                UnitScreen(
                    lesson = unit,
                    languageCode = "en",
                    place = null,
                    actions = UnitActions(onBack = {}, onFinished = {}, onNextUnit = {}),
                )
            }
        }
        composeRule.onNodeWithContentDescription("Page 3").performClick()
    }

    @Test
    fun practiceAgainOnTheDonePageReturnsToThePracticePage() {
        showDonePageOf(lessonWithPractice)

        composeRule.onNodeWithTag(UNIT_PRACTICE_AGAIN_TAG).performClick()

        composeRule.onNodeWithText("Which one did you hear?").assertIsDisplayed()
    }

    @Test
    fun aUnitWithoutPracticeHasNoPracticeAgain() {
        showDonePageOf(lesson)

        composeRule.onNodeWithTag(UNIT_PRACTICE_AGAIN_TAG).assertDoesNotExist()
    }

    @Test
    fun aWrongQuizAnswerExplainsAndCanBeTriedOnceMore() {
        val question =
            QuizQuestion.Pick(
                question = "Which letter is bā?",
                options = listOf("tā", "bā"),
                correctIndex = 1,
                explanation = "bā has one dot under it.",
            )
        composeRule.setContent {
            AwnTheme(field = LearnField) { QuizPage(listOf(question), onContinue = {}) }
        }

        composeRule.onNodeWithText("tā").performClick()
        composeRule.onNodeWithText("bā has one dot under it.").assertIsDisplayed()
        composeRule.onNodeWithText("Try once more").performClick()
        composeRule.onNodeWithText("bā has one dot under it.").assertDoesNotExist()
        composeRule.onNodeWithText("tā").performClick()

        composeRule.onNodeWithText("Try once more").assertDoesNotExist()
        composeRule.onNodeWithText("Continue").assertIsDisplayed()
    }
}
