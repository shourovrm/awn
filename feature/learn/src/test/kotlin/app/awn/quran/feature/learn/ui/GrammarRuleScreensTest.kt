package app.awn.quran.feature.learn.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.LearnField
import app.awn.quran.feature.learn.course.CourseContentReader
import app.awn.quran.feature.learn.course.LessonBlock
import app.awn.quran.feature.learn.course.LessonText
import app.awn.quran.feature.learn.course.PathState
import app.awn.quran.feature.learn.course.ReadingPart
import app.awn.quran.feature.learn.course.TrackUnit
import app.awn.quran.feature.learn.session.RoundTripFrequency
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GrammarRuleScreensTest {

    @get:Rule val composeRule = createComposeRule()

    private val names = ReadingPart(number = 1, title = "Naming words", lessonCount = 2)
    private val verbs = ReadingPart(number = 2, title = "Doing words", lessonCount = 1)

    private val rules =
        listOf(
            GrammarRuleEntry(
                TrackUnit("grammar-01", 1, "Three kinds of words", PathState.Done, part = names),
                afterSet = 1,
            ),
            GrammarRuleEntry(
                TrackUnit("grammar-02", 2, "The word al", PathState.Next, part = names),
                afterSet = 4,
            ),
            GrammarRuleEntry(
                TrackUnit("grammar-14", 3, "The past tense", PathState.Upcoming, part = verbs),
                afterSet = 9,
            ),
        )

    @Test
    fun theRulesSitUnderTheirPartsAndDoneOnesAreMarked() {
        composeRule.setContent {
            AwnTheme(field = LearnField) {
                GrammarRulesScreen(rules = rules, onOpen = {}, onBack = {})
            }
        }

        composeRule.onNodeWithText("Naming words").assertIsDisplayed()
        composeRule.onNodeWithText("Doing words").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Done").assertIsDisplayed()
        composeRule.onNodeWithText("After set 4").assertIsDisplayed()
        composeRule.onNodeWithText("After set 1").assertDoesNotExist()
    }

    @Test
    fun aTapOpensThatRule() {
        val opened = mutableListOf<String>()
        composeRule.setContent {
            AwnTheme(field = LearnField) {
                GrammarRulesScreen(rules = rules, onOpen = { opened += it }, onBack = {})
            }
        }

        composeRule.onNodeWithText("2 · The word al").performClick()

        assertEquals(listOf("grammar-02"), opened)
    }

    private val lesson =
        CourseContentReader.parse(
                """{"formatVersion":1,"references":[],"lessons":[
            {"id":"grammar-01","course":"grammar","part":1,"order":1,"afterSet":1,"licence":"x",
            "reviewed":false,"languages":{"en":{"title":"Three kinds of words","screens":[
            {"kind":"screen","title":"Words that name","blocks":[
              {"type":"paragraph","text":"A naming word names a thing."}]},
            {"kind":"screen","title":"Words that do","blocks":[
              {"type":"paragraph","text":"A doing word tells what happened."},
              {"type":"words","mark":null,"items":[
                {"keys":["2:7:1","2:30:3"],"caption":"c","letters":[]}]}]}]}}}]}""",
            )
            .lessons
            .single()

    @Test
    fun aRulePageShowsAllItsTextAndOpensPractice() {
        var practised = 0
        composeRule.setContent {
            AwnTheme(field = LearnField) {
                GrammarRuleScreen(
                    text = textWithoutWords(),
                    onPractise = { practised++ },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Three kinds of words").assertIsDisplayed()
        composeRule.onNodeWithText("A naming word names a thing.").assertIsDisplayed()
        composeRule.onNodeWithText("A doing word tells what happened.").assertIsDisplayed()
        composeRule.onNodeWithText("Practise this rule").performScrollTo().performClick()

        assertEquals(1, practised)
    }

    // Word tiles load their Arabic from the Quran pack, which a screen test does not have.
    private fun textWithoutWords(): LessonText {
        val text = lesson.text("en")
        return text.copy(
            screens =
                text.screens.map { screen ->
                    screen.copy(
                        blocks = screen.blocks.filterNot { it is LessonBlock.Words },
                    )
                },
        )
    }

    @Test
    fun aRuleIsListedForAWordOneOfItsTilesShows() {
        val frequency = RoundTripFrequency()
        val shown = frequency.rankOf(WordKey(2, 30, 3))

        assertEquals(listOf(lesson), rulesShowingWord(shown, listOf(lesson), "en", frequency))
        assertEquals(
            emptyList<Any>(),
            rulesShowingWord(shown + 1, listOf(lesson), "en", frequency),
        )
    }
}
