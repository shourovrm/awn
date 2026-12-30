package app.awn.quran.feature.learn.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.awn.quran.core.ui.components.UNDO_ACTION_TAG
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.LearnField
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.PathState
import app.awn.quran.feature.learn.course.ReadingPart
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.course.TrackUnit
import app.awn.quran.feature.learn.progress.UndoStudyReset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A user who chose to start with the letters saw every Tajweed unit as a dead row: the rows looked
 * like the open ones but a tap did nothing. The note under the title says when to start; the units
 * open at any time.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TrackScreenTest {

    @get:Rule val composeRule = createComposeRule()

    @Test
    fun aTajweedUnitOpensBeforeReadingIsDone() {
        val unit = TrackUnit("makharij", 1, "Where letters come from", PathState.Next)
        val summary = TrackSummary(LearnTrack.Tajweed, 0, 1, next = unit, opensAfterReadingPart = 7)
        val opened = mutableListOf<String>()

        composeRule.setContent {
            AwnTheme(field = LearnField) {
                TrackScreen(
                    summary = summary,
                    units = listOf(unit),
                    onOpen = { opened += it.id },
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithText("1 · Where letters come from").performClick()

        assertEquals(listOf("makharij"), opened)
    }

    @Test
    fun aStartedPartCanBeStartedAgainAndUndone() {
        val letters = ReadingPart(number = 1, title = "The letters", lessonCount = 2)
        val units =
            listOf(
                TrackUnit("a", 1, "Alif to thā", PathState.Done, part = letters),
                TrackUnit("b", 2, "Jīm to khā", PathState.Next, part = letters),
            )
        val summary = TrackSummary(LearnTrack.Reading, 1, 2, units[1], null, partCount = 1)
        val cleared = mutableListOf<Set<String>>()
        var undos = 0
        composeRule.setContent {
            AwnTheme(field = LearnField) {
                TrackScreen(
                    summary = summary,
                    units = units,
                    onOpen = {},
                    onBack = {},
                    onStartLessonsAgain = {
                        cleared += it
                        UndoStudyReset { undos++ }
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Part options").performClick()
        composeRule.onNodeWithText("Start this part again").performClick()
        composeRule.onNodeWithText("Start The letters again?").assertIsDisplayed()
        composeRule.onNodeWithText("Start again").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(setOf("a", "b")), cleared)

        composeRule.onNodeWithTag(UNDO_ACTION_TAG).performClick()
        composeRule.waitForIdle()
        assertEquals(1, undos)
    }

    @Test
    fun aPartOfSeveralLessonsHasAHeadingAndSingleLessonPartsShareOne() {
        val letters = ReadingPart(number = 1, title = "The letters", lessonCount = 2)
        fun single(number: Int, title: String) =
            TrackUnit(
                "part-$number",
                number,
                title,
                PathState.Upcoming,
                part = ReadingPart(number, title, lessonCount = 1),
            )
        val units =
            listOf(
                TrackUnit("a", 1, "Alif to thā", PathState.Next, listOf("ا", "ب"), letters),
                TrackUnit("b", 2, "Jīm to khā", PathState.Upcoming, listOf("ج", "ح"), letters),
                single(2, "Where letters are made"),
                single(3, "Letter forms"),
            )
        val summary = TrackSummary(LearnTrack.Reading, 0, 4, units[0], null, partCount = 3)

        composeRule.setContent {
            AwnTheme(field = LearnField) { TrackScreen(summary, units, onOpen = {}, onBack = {}) }
        }

        composeRule.onNodeWithText("Part 1 of 3, The letters").assertIsDisplayed()
        composeRule.onAllNodesWithText("Part 1, The letters").assertCountEquals(1)
        composeRule.onNodeWithText("ا ب").assertIsDisplayed()
        composeRule.onAllNodesWithText("The other parts").assertCountEquals(1)
    }
}
