package app.awn.quran.feature.learn.ui

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.awn.quran.core.ui.theme.AwnTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The user (2026-10-22): "In learning, one cannot change his learning style even if he wanted; so
 * if someone pressed he does not know the arabic letters, he can't go back; this option is
 * available to change style in hifz." The first question can be answered again: the same screen
 * opens with the current answer ticked, and Back returns to the page it was opened from.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CourseChoicesTest {

    @get:Rule val composeRule = createComposeRule()

    private var savedLevel: ReadingLevel? = null

    private fun showChoices(initialLevel: ReadingLevel) {
        composeRule.setContent {
            AwnTheme {
                FirstOpenScreen(
                    initialLevel = initialLevel,
                    onContinue = { savedLevel = it },
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun theScreenOpensWithTheCurrentChoicesTicked() {
        showChoices(ReadingLevel.NotYet)

        composeRule.onNodeWithText("Not yet").assertIsSelected()
        composeRule.onNodeWithText("Slowly").assertIsNotSelected()
        composeRule.onNodeWithText("Yes").assertIsNotSelected()
    }

    @Test
    fun someoneWhoChoseLetterLessonsCanSwitchToWords() {
        showChoices(ReadingLevel.NotYet)

        composeRule.onNodeWithText("Yes").performClick()
        composeRule.onNodeWithText("Start").performClick()

        assertEquals(ReadingLevel.Yes, savedLevel)
    }

    @Test
    fun someoneWhoChoseWordsCanSwitchToLetterLessons() {
        showChoices(ReadingLevel.Yes)

        composeRule.onNodeWithText("Not yet").performClick()
        composeRule.onNodeWithText("Start").performClick()

        assertEquals(ReadingLevel.NotYet, savedLevel)
    }

    @Test
    fun aSlowReaderCanAskForTheCheck() {
        showChoices(ReadingLevel.NotYet)

        composeRule.onNodeWithText("Slowly").performClick()
        composeRule.onNodeWithText("Start").performClick()

        assertEquals(ReadingLevel.Slowly, savedLevel)
    }

    @Test
    fun backFromTheChoicesReturnsToTheMorePage() {
        assertEquals(LearnRoute.More, learnBackFrom(LearnRoute.CourseChoices))
    }
}
