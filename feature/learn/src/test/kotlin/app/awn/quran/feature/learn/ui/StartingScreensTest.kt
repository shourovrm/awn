package app.awn.quran.feature.learn.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.course.StudyGoal
import app.awn.quran.feature.learn.sound.LocalUnitSounds
import app.awn.quran.feature.learn.sound.UnitSounds
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The reading check and the goal question, as the user answers them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StartingScreensTest {

    @get:Rule val composeRule = createComposeRule()

    private val playedWords = mutableListOf<WordKey>()
    private val startedParts = mutableListOf<Int>()
    private var allKnownCount = 0

    private val sounds =
        object : UnitSounds {
            override suspend fun playClips(clipIds: List<String>, speed: Float) = false

            override suspend fun playWord(word: WordKey): Boolean {
                playedWords += word
                return true
            }

            override suspend fun playWords(ayah: AyahRef, first: Int, last: Int) = false

            override fun stop() = Unit
        }

    private fun showCheck() {
        composeRule.setContent {
            AwnTheme {
                CompositionLocalProvider(LocalUnitSounds provides sounds) {
                    ReadingCheckScreen(
                        partTitle = { "Title of part $it" },
                        onStart = { startedParts += it },
                        onAllKnown = { allKnownCount++ },
                        onBack = {},
                    )
                }
            }
        }
    }

    private fun tap(text: String) {
        composeRule.onNodeWithText(text).performClick()
    }

    @Test
    fun theCheckStartsWithTheLetters() {
        showCheck()

        composeRule.onNodeWithText("1 of 6").assertExists()
        composeRule.onNodeWithText("Do you know these letters?").assertExists()
        composeRule.onNodeWithText("ج ع ق ه").assertExists()
    }

    @Test
    fun aWordStepPlaysItsWord() {
        showCheck()
        tap("Yes")

        composeRule.onNodeWithText("Read this aloud").assertExists()
        composeRule.onNodeWithContentDescription("Play sound").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(WordKey(2, 29, 3)), playedWords)
    }

    @Test
    fun notKnowingAWordStartsOnItsPart() {
        showCheck()
        tap("Yes")
        tap("Yes, the same")

        tap("Not yet")

        composeRule.onNodeWithText("Start with Title of part 8").assertExists()
        composeRule.onNodeWithText("Parts 1 to 7 are marked as known.").assertExists()
        tap("Start")
        assertEquals(listOf(8), startedParts)
    }

    @Test
    fun theFirstLetterCanBeChosenInsteadOfTheResult() {
        showCheck()
        tap("Yes")
        tap("Not yet")

        tap("Start from the first letter")

        assertEquals(listOf(1), startedParts)
    }

    @Test
    fun notKnowingTheLettersStartsAtTheFirstLetters() {
        showCheck()

        tap("Not yet")

        composeRule.onNodeWithText("Start with the first letters.").assertExists()
        composeRule.onNodeWithText("Start from the first letter").assertDoesNotExist()
    }

    @Test
    fun knowingEveryStepSaysSoOnce() {
        showCheck()
        tap("Yes")
        repeat(WORD_STEPS) { tap("Yes, the same") }

        assertEquals(1, allKnownCount)
        assertEquals(emptyList<Int>(), startedParts)
    }

    @Test
    fun theGoalQuestionOpensOnTheSavedGoal() {
        composeRule.setContent {
            AwnTheme { GoalQuestionScreen(onStart = {}, initialGoal = StudyGoal.Tajweed) }
        }

        composeRule.onNodeWithText("Recite better").assertIsSelected()
    }

    @Test
    fun theGoalQuestionGivesTheChosenGoal() {
        val chosen = mutableListOf<StudyGoal>()
        composeRule.setContent { AwnTheme { GoalQuestionScreen(onStart = { chosen += it }) } }
        composeRule.onNodeWithText("Understand the meaning").assertIsSelected()

        composeRule.onNodeWithText("Recite better").performClick()
        composeRule.onNodeWithText("Start").performClick()

        assertEquals(listOf(StudyGoal.Tajweed), chosen)
    }

    private companion object {
        const val WORD_STEPS = 5
    }
}
