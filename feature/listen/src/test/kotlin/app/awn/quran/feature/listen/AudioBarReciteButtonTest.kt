package app.awn.quran.feature.listen

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.ui.theme.AwnTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The idle bar offers Recite by name; while audio plays the bar holds playback only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AudioBarReciteButtonTest {
    @get:Rule val composeRule = createComposeRule()

    private var recites = 0
    private var stops = 0

    private fun actions(withRecite: Boolean) =
        AudioBarActions(
            onPlay = {},
            onPause = {},
            onStop = { stops += 1 },
            onPrevious = {},
            onNext = {},
            onOpenOptions = {},
            onChooseStart = {},
            onDismissStartChoices = {},
            onDownload = {},
            onStream = {},
            onRecite = if (withRecite) ({ recites += 1 }) else null,
        )

    private val playing =
        AudioBarState.Active(
            isPlaying = true,
            ayah = AyahRef(2, 8),
            surahName = "Al-Baqarah",
            reciterName = "Mishary Alafasy",
        )

    private fun show(state: AudioBarState, withRecite: Boolean = true) {
        composeRule.setContent {
            AwnTheme { AudioBarContent(state, startChoices = emptyList(), actions(withRecite)) }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun theIdleBarEndsWithRecite() {
        show(AudioBarState.Idle(reciterName = "Mishary Alafasy", hasError = false))

        composeRule.onNodeWithText("Recite").performClick()

        assertEquals(1, recites)
    }

    @Test
    fun thePlayingBarNamesTheAyahAndHasPlaybackOnly() {
        show(playing)

        composeRule.onNodeWithText("Al-Baqarah 2:8").assertIsDisplayed()
        composeRule.onNodeWithText("Mishary Alafasy").assertIsDisplayed()
        composeRule.onNodeWithText("Recite").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Pause").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Stop").performClick()

        assertEquals(1, stops)
    }

    @Test
    fun withoutAReciteActionThereIsNoReciteButton() {
        show(
            AudioBarState.Idle(reciterName = "Mishary Alafasy", hasError = false),
            withRecite = false,
        )

        composeRule.onNodeWithText("Recite").assertDoesNotExist()
    }
}
