package app.awn.quran.feature.learn.ui

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.awn.quran.core.ui.components.UNDO_ACTION_TAG
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.LearnField
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.progress.StoredStudy
import app.awn.quran.feature.learn.progress.StudySection
import app.awn.quran.feature.learn.progress.UndoStudyReset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StartAgainScreenTest {

    @get:Rule val composeRule = createComposeRule()

    private val cleared = mutableListOf<StudySection>()
    private var undos = 0

    private fun summary(track: LearnTrack, done: Int) =
        TrackSummary(track, done, unitCount = 10, next = null, opensAfterReadingPart = null)

    private fun showPage(figures: StartAgainFigures = started) {
        composeRule.setContent {
            AwnTheme(field = LearnField) {
                StartAgainScreen(
                    figures = figures,
                    onStartAgain = { section ->
                        cleared += section
                        UndoStudyReset { undos++ }
                    },
                    onBack = {},
                )
            }
        }
    }

    private val started =
        StartAgainFigures(
            reading = summary(LearnTrack.Reading, done = 3),
            tajweed = summary(LearnTrack.Tajweed, done = 0),
            words = 24,
            rules = 3,
            hifzPages = 2,
            stored =
                StoredStudy(
                    sections =
                        setOf(StudySection.ReadArabic, StudySection.WordsAndGrammar),
                    revisionAyahs = 0,
                ),
        )

    @Test
    fun eachRowShowsWhatWouldBeLost() {
        showPage()

        composeRule.onNodeWithText("3 of 10 lessons done").assertIsDisplayed()
        composeRule.onNodeWithText("24 words, 3 rules").assertIsDisplayed()
        composeRule.onNodeWithText("2 pages memorised").assertIsDisplayed()
        composeRule.onNodeWithText("The four above, together").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aSectionWithNothingInItReadsNotStartedAndCannotBeTapped() {
        showPage()

        composeRule.onNodeWithText("Not started").assertIsDisplayed()
        composeRule.onNodeWithText("Tajweed").assertHasNoClickAction()
    }

    @Test
    fun confirmingStartsTheSectionAgainAndUndoPutsItBack() {
        showPage()

        composeRule.onNodeWithText("Words and grammar").performClick()
        composeRule.onNodeWithText("Start Words and grammar again?").assertIsDisplayed()
        composeRule.onNode(hasText("Start again") and hasClickAction()).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(StudySection.WordsAndGrammar), cleared)
        composeRule.onNodeWithText("Started again").assertIsDisplayed()
        composeRule.onNodeWithTag(UNDO_ACTION_TAG).performClick()
        composeRule.waitForIdle()

        assertEquals(1, undos)
        composeRule.onNodeWithText("Started again").assertDoesNotExist()
    }

    @Test
    fun keepingProgressChangesNothing() {
        showPage()

        composeRule.onNodeWithText("Hifz").performClick()
        composeRule.onNodeWithText("Keep my progress").performClick()
        composeRule.waitForIdle()

        assertEquals(emptyList<StudySection>(), cleared)
    }
}
