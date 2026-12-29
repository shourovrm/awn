package app.awn.quran.feature.read

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.TranslationId
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.read.quran.QuranScreen
import app.awn.quran.feature.read.quran.QuranScreenSlots
import app.awn.quran.feature.read.quran.QuranTarget
import app.awn.quran.feature.read.settings.PageView
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The More sheet and the Go to page dialog on the real screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QuranMenusRenderTest {
    @get:Rule val composeRule = createComposeRule()

    @get:Rule val inlinePageWork = InlinePageWorkRule()

    private val fixture = ReadFixture()

    private val isSlider = SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)

    private fun showScreen(view: PageView, target: QuranTarget = QuranTarget.Page(1)) {
        runBlocking { fixture.store.update { it.copy(pageView = view) } }
        composeRule.setContent {
            AwnTheme {
                QuranScreen(
                    fixture.dependencies,
                    QuranScreenSlots.Empty,
                    target = target,
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun theLineByLineSheetListsEveryLayer() {
        showScreen(PageView.LineByLine)

        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("Arabic").onFirst().assertExists()
        composeRule.onNodeWithText("Saheeh International").assertExists()
        composeRule.onNodeWithText("Transliteration").assertExists()
        // Word by word names the language of its meanings; the fixture has only English.
        composeRule.onNodeWithText("Word by word · English").assertExists()
    }

    @Test
    fun theMushafSheetHasNoLayers() {
        showScreen(PageView.Mushaf)

        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("Transliteration").assertCountEquals(0)
    }

    @Test
    fun lineByLineTextSizeHasOneRowPerVisibleLayer() {
        runBlocking {
            fixture.store.update {
                it.copy(
                    translations = listOf(TranslationId("en_saheeh")),
                    showTransliteration = true,
                    showWordByWord = true,
                )
            }
        }
        showScreen(PageView.LineByLine)

        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.waitForIdle()

        // Arabic, a translation, transliteration and word by word are all ticked above.
        composeRule.onAllNodes(isSlider).assertCountEquals(4)
    }

    @Test
    fun theMushafHasOneTextSize() {
        showScreen(PageView.Mushaf)

        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodes(isSlider).assertCountEquals(1)
    }

    @Test
    fun goToPageOpensFocusedAndFilledWithTheCurrentPage() {
        showScreen(PageView.Mushaf)

        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("Go to page").performScrollTo().performClick()
        composeRule.waitForIdle()

        val pageField = composeRule.onAllNodes(hasSetTextAction())[0]
        pageField.assertIsFocused()
        pageField.assertTextContains("1")
    }

    @Test
    fun aSelectedAyahShowsItsReferenceAndNamedActions() {
        showScreen(PageView.LineByLine, target = QuranTarget.Ayah(AyahRef(1, 1)))

        composeRule.onNodeWithText("Al-Fatihah 1:1").assertExists()
        for (label in listOf("Play", "Recite", "Bookmark", "Copy", "Share")) {
            composeRule.onNodeWithText(label).assertExists()
        }
    }
}
