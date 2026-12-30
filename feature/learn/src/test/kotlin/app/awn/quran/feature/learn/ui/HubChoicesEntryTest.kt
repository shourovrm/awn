package app.awn.quran.feature.learn.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.session.TodayQueue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The More page has a row that opens the first question again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HubChoicesEntryTest {

    @get:Rule val composeRule = createComposeRule()

    private fun showMorePage(onChangeChoices: () -> Unit = {}, onStartAgain: () -> Unit = {}) {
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
                onChangeChoices = onChangeChoices,
                onStartAgain = onStartAgain,
            )
        val state =
            HubState(
                queue = TodayQueue.Empty,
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
        composeRule.setContent { AwnTheme { LearnMoreScreen(state, actions, onBack = {}) } }
        composeRule.waitForIdle()
    }

    @Test
    fun theMorePageOffersTheLessonLanguage() {
        showMorePage()

        composeRule.onNodeWithText("Lesson language").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theMorePageOffersToStartAgain() {
        var opened = 0
        showMorePage(onStartAgain = { opened += 1 })

        composeRule.onNodeWithText("Start again").performScrollTo().performClick()

        assertEquals(1, opened)
    }

    @Test
    fun theMorePageOpensTheFirstQuestion() {
        var opened = 0
        showMorePage(onChangeChoices = { opened += 1 })

        composeRule.onNodeWithText("Where to start").performScrollTo().performClick()

        assertEquals(1, opened)
    }
}
