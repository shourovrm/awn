package app.awn.quran.feature.read.listenmode

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.core.ui.theme.ColourMode
import app.awn.quran.feature.read.ReadFixture
import app.awn.quran.player.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class ListenModeScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val fixture = ReadFixture()
    private val fatiha = AyahRef(1, 1)
    private var closed = 0

    private fun show(playback: PlaybackState) {
        fixture.player.currentState.value = playback
        composeRule.setContent {
            AwnTheme {
                ListenModeScreen(
                    fixture.dependencies,
                    ListenModeSlots(
                        audioBar = { Text("audio bar") },
                        playOptions = { _, _, _ -> Text("play options") },
                        onPlayFrom = {},
                        colours = ColourMode.Awn,
                        onChooseColours = {},
                        onOpenTranslations = {},
                    ),
                    page = 1,
                    onRotate = {},
                    onClose = { closed++ },
                )
            }
        }
        composeRule.waitForIdle()
    }

    private val paused = PlaybackState.Paused("alafasy", fatiha, positionMs = 0)

    @Test
    fun theAyahItsTranslationAndTheControlsShow() {
        show(paused)

        composeRule.onNodeWithText("In the name of Allah").assertExists()
        composeRule.onNodeWithText("Al-Fatihah 1:1").assertExists()
        composeRule.onNodeWithText("1 of 7").assertExists()
        composeRule.onNodeWithText("audio bar").assertDoesNotExist()
    }

    @Test
    fun theButtonsPlayAndClose() {
        show(paused)

        composeRule.onNodeWithContentDescription("Play").performClick()
        composeRule.onNodeWithContentDescription("Next ayah").performClick()
        composeRule.onNodeWithContentDescription("Close").performClick()

        assertEquals(1, fixture.player.nextCalls)
        assertEquals(1, closed)
    }

    @Test
    fun aSwipeToTheRightIsTheNextAyah() {
        show(paused)

        composeRule.onNodeWithText("In the name of Allah").performTouchInput { swipeRight() }
        assertEquals(1, fixture.player.nextCalls)
        composeRule.onNodeWithText("In the name of Allah").performTouchInput { swipeLeft() }
        assertEquals(1, fixture.player.previousCalls)
    }

    @Test
    fun theAudioBarShowsWhileNothingPlays() {
        show(PlaybackState.Downloading(doneBytes = 1, totalBytes = 2))

        composeRule.onNodeWithText("audio bar").assertExists()
        composeRule.onNodeWithContentDescription("Next ayah").assertDoesNotExist()
    }
}
