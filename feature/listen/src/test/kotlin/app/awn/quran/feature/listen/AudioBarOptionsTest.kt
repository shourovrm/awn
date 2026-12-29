package app.awn.quran.feature.listen

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.ui.theme.AwnTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The user once could not change the reciter from the Quran page: the way in was a tap on the name,
 * which looked like a label and was missing while audio played. The name now carries an arrow and
 * opens the play options, which hold the reciter, in every state of the bar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AudioBarOptionsTest {
    @get:Rule val composeRule = createComposeRule()

    private var optionsOpens = 0

    private val actions =
        AudioBarActions(
            onPlay = {},
            onPause = {},
            onStop = {},
            onPrevious = {},
            onNext = {},
            onOpenOptions = { optionsOpens += 1 },
            onChooseStart = {},
            onDismissStartChoices = {},
            onDownload = {},
            onStream = {},
        )

    private fun active(isPlaying: Boolean) =
        AudioBarState.Active(isPlaying, AyahRef(2, 8), "Al-Baqarah", "Mishary Alafasy")

    private fun show(state: AudioBarState) {
        composeRule.setContent {
            AwnTheme { AudioBarContent(state, startChoices = emptyList(), actions = actions) }
        }
        composeRule.waitForIdle()
    }

    private fun tapOptions() {
        composeRule.onNodeWithContentDescription("Play options").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play options").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun theIdleBarOpensTheOptions() {
        show(AudioBarState.Idle(reciterName = "Mishary Alafasy", hasError = false))

        tapOptions()

        assertEquals(1, optionsOpens)
    }

    @Test
    fun theOptionsOpenBeforeTheNamesLoad() {
        show(AudioBarState.Idle(reciterName = "", hasError = false))

        tapOptions()

        assertEquals(1, optionsOpens)
    }

    @Test
    fun theOptionsOpenAfterAFailure() {
        show(AudioBarState.Idle(reciterName = "Mishary Alafasy", hasError = true))

        tapOptions()

        assertEquals(1, optionsOpens)
    }

    @Test
    fun thePlayingBarOpensTheOptions() {
        show(active(isPlaying = true))

        tapOptions()

        assertEquals(1, optionsOpens)
    }

    @Test
    fun thePausedBarOpensTheOptions() {
        show(active(isPlaying = false))

        tapOptions()

        assertEquals(1, optionsOpens)
    }
}
