package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Word
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import app.awn.quran.core.quranfont.LocalQuranPrint
import app.awn.quran.core.quranfont.QuranPrint
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.course.LessonBlock
import app.awn.quran.feature.learn.course.WordMark
import app.awn.quran.feature.learn.course.WordTile
import app.awn.quran.feature.learn.sound.LocalUnitSounds
import app.awn.quran.feature.learn.sound.UnitSounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A tile of three to six words is wide: it takes its row by itself at the full width, and its words
 * stay inside it at the width of a phone and at a large font scale.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp")
class WideWordTileTest {

    @get:Rule val composeRule = createComposeRule()

    private val phraseWords =
        listOf("alhamdu", "lillahi", "rabbi", "l-alamina", "arrahmani", "arrahimi")

    private val quranText =
        FakeQuranTextRepository(
            wordsByAyah =
                mutableMapOf(
                    AyahRef(1, 2) to
                        phraseWords.mapIndexed { index, text ->
                            Word(WordKey(1, 2, index + 1), text, null, null)
                        },
                    AyahRef(78, 1) to listOf(Word(WordKey(78, 1, 1), "amma", null, null)),
                ),
        )

    private val sounds =
        object : UnitSounds {
            override suspend fun playClips(clipIds: List<String>, speed: Float) = false

            override suspend fun playWord(word: WordKey) = true

            override suspend fun playWords(ayah: AyahRef, first: Int, last: Int) = true

            override fun stop() = Unit
        }

    private val narrow = WordTile(listOf(WordKey(78, 1, 1)), "amma", emptyList())

    private fun phrase(wordCount: Int): WordTile =
        WordTile(
            keys = (1..wordCount).map { WordKey(1, 2, it) },
            caption = "alhamdu lillahi rabbi, praise is Allah's",
            letters = emptyList(),
        )

    private fun show(fontScale: Float, items: List<WordTile>) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
                LocalQuranPrint provides QuranPrint(quranText = quranText),
                LocalUnitSounds provides sounds,
            ) {
                AwnTheme {
                    Box(Modifier.width(360.dp)) {
                        WordTiles(LessonBlock.Words(WordMark.Ending, items))
                    }
                }
            }
        }
    }

    private fun tileBounds(index: Int): Rect =
        composeRule.onAllNodesWithTag(WORD_TILE_TAG)[index].fetchSemanticsNode().boundsInRoot

    @Test
    fun aThreeWordTileIsAloneOnItsRowAtFullWidth() {
        show(1f, listOf(narrow, narrow, phrase(3), narrow, narrow))

        composeRule.onAllNodesWithTag(WORD_TILE_TAG)[2].assertWidthIsEqualTo(360.dp)
        assertTrue(tileBounds(2).top >= tileBounds(1).bottom)
        assertTrue(tileBounds(3).top >= tileBounds(2).bottom)
    }

    @Test
    fun aRowOfTwoNormalTilesAfterAWideTileIsUnchanged() {
        show(1f, listOf(phrase(3), narrow, narrow))

        val normalWidth = (360.dp - AwnSpacing.small) / 2
        composeRule.onAllNodesWithTag(WORD_TILE_TAG)[1].assertWidthIsEqualTo(normalWidth)
        composeRule.onAllNodesWithTag(WORD_TILE_TAG)[2].assertWidthIsEqualTo(normalWidth)
        assertEquals(tileBounds(1).top, tileBounds(2).top, 0.5f)
    }

    @Test
    fun aNarrowTileBeforeAWideTileKeepsItsHalfOfTheRow() {
        show(1f, listOf(narrow, phrase(3)))

        composeRule
            .onAllNodesWithTag(WORD_TILE_TAG)[0]
            .assertWidthIsEqualTo((360.dp - AwnSpacing.small) / 2)
        composeRule.onAllNodesWithTag(WORD_TILE_TAG)[1].assertWidthIsEqualTo(360.dp)
        assertTrue(tileBounds(1).top >= tileBounds(0).bottom)
    }

    @Test
    fun aSixWordPhraseIsFullyShownAt360dp() {
        assertPhraseFullyShown(fontScale = 1f)
    }

    @Test
    fun aSixWordPhraseIsFullyShownAt360dpAtFontScale1point3() {
        assertPhraseFullyShown(fontScale = 1.3f)
    }

    private fun assertPhraseFullyShown(fontScale: Float) {
        show(fontScale, listOf(phrase(6)))

        val tile = tileBounds(0)
        for (word in phraseWords) {
            val bounds = composeRule.onNodeWithText(word).fetchSemanticsNode().boundsInRoot
            val startsInside = bounds.left >= tile.left && bounds.top >= tile.top
            val endsInside = bounds.right <= tile.right && bounds.bottom <= tile.bottom
            assertTrue("$word is cut off by its tile", startsInside && endsInside)
        }
    }
}
