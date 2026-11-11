package app.awn.quran.feature.learn.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Word
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import app.awn.quran.core.quranfont.LocalQuranPrint
import app.awn.quran.core.quranfont.QuranPrint
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.learn.course.CourseContentReader
import app.awn.quran.feature.learn.course.LessonBlock
import app.awn.quran.feature.learn.course.WordMark
import app.awn.quran.feature.learn.sound.LocalUnitSounds
import app.awn.quran.feature.learn.sound.UnitSounds
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One call the tiles make to the sound: a single word, or words [first] to [last] of [ayah]. */
private sealed interface SoundCall

private data class WordCall(val word: WordKey) : SoundCall

private data class RangeCall(val ayah: AyahRef, val first: Int, val last: Int) : SoundCall

/** Word tiles: a tap plays the tile, Play all plays every tile, the surah name opens the ayah. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WordTilesTest {

    @get:Rule val composeRule = createComposeRule()

    private val calls = mutableListOf<SoundCall>()
    private val openedAyahs = mutableListOf<AyahRef>()
    private var canPlay = true

    private val sounds =
        object : UnitSounds {
            override suspend fun playClips(clipIds: List<String>, speed: Float) = false

            override suspend fun playWord(word: WordKey): Boolean {
                calls += WordCall(word)
                return canPlay
            }

            override suspend fun playWords(ayah: AyahRef, first: Int, last: Int): Boolean {
                calls += RangeCall(ayah, first, last)
                return canPlay
            }

            override fun stop() = Unit
        }

    private val quranText =
        FakeQuranTextRepository(
            wordsByAyah =
                mutableMapOf(
                    AyahRef(2, 6) to listOf(Word(WordKey(2, 6, 1), "inna", null, null)),
                    AyahRef(78, 1) to listOf(Word(WordKey(78, 1, 1), "amma", null, null)),
                    AyahRef(2, 8) to
                        listOf(
                            Word(WordKey(2, 8, 3), "may", null, null),
                            Word(WordKey(2, 8, 4), "yaqulu", null, null),
                        ),
                ),
        )

    private val block =
        CourseContentReader.parse(
                """{"formatVersion":1,"references":[],"lessons":[{"id":"tajweed-15",
            "course":"tajweed","order":15,"introducedBy":[],"licence":"x","reviewed":false,
            "languages":{"en":{"title":"Nasal sound","screens":[
            {"kind":"screen","title":"Held","blocks":[
              {"type":"words","mark":"ghunnah","items":[
                {"keys":["2:6:1"],"caption":"inna","letters":[2]},
                {"keys":["78:1:1"],"caption":"amma","letters":[]},
                {"keys":["2:8:3","2:8:4"],"caption":"may-yaqulu","letters":[3,4]}]},
              {"type":"tip","text":"Pinch your nose."}]}]}}}]}""",
            )
            .lessons
            .single()
            .text("en")
            .screens
            .single()
            .blocks

    private fun show() {
        composeRule.setContent {
            AwnTheme {
                CompositionLocalProvider(
                    LocalQuranPrint provides QuranPrint(quranText = quranText),
                    LocalUnitSounds provides sounds,
                    LocalOpenAyah provides { ayah -> openedAyahs += ayah },
                ) {
                    LessonBlocks(block)
                }
            }
        }
    }

    @Test
    fun theWordsBlockKeepsItsMarkAndLetters() {
        val words = block.first() as LessonBlock.Words

        assertEquals(WordMark.Ghunnah, words.mark)
        assertEquals(listOf(2), words.items.first().letters)
        assertEquals(LessonBlock.Tip("Pinch your nose."), block[1])
    }

    @Test
    fun tappingATilePlaysItsWord() {
        show()

        composeRule.onNodeWithText("amma").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(WordCall(WordKey(78, 1, 1))), calls)
    }

    @Test
    fun playAllPlaysEveryTileInOrder() {
        show()

        composeRule.onNodeWithText("Play all").performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                WordCall(WordKey(2, 6, 1)),
                WordCall(WordKey(78, 1, 1)),
                RangeCall(AyahRef(2, 8), 3, 4),
            ),
            calls,
        )
    }

    @Test
    fun aTileOfTwoWordsPlaysThemAsOneStretch() {
        show()

        composeRule.onNodeWithText("may-yaqulu").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(RangeCall(AyahRef(2, 8), 3, 4)), calls)
    }

    @Test
    fun aTileThatCannotPlayShowsTheLine() {
        canPlay = false
        show()

        composeRule.onNodeWithText("may-yaqulu").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Can't play this now").assertIsDisplayed()
    }

    @Test
    fun theAyahLinkOpensTheAyahOfTheWord() {
        show()

        composeRule.onAllNodesWithTag(WORD_TILE_AYAH_TAG)[1].performClick()

        assertEquals(listOf(AyahRef(78, 1)), openedAyahs)
    }

    @Test
    fun theTipIsShown() {
        show()

        composeRule.onNodeWithText("Pinch your nose.").assertExists()
    }
}
