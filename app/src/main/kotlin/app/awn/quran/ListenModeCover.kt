package app.awn.quran

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.awn.quran.feature.read.settings.ScreenOrientation

/**
 * Whether listen mode covers the Quran screen, and how it is held. It is a layer over the screen
 * and not a place of its own: the reader under it keeps following the audio, so closing it shows
 * the page of the ayah just heard.
 */
internal class ListenModeCover(
    startPage: MutableState<Int?>,
    orientation: MutableState<ScreenOrientation?>,
) {
    /** The page it was opened from, or null while it is closed. */
    var startPage: Int? by startPage
        private set

    /** Null until the rotate button is used. */
    var orientation: ScreenOrientation? by orientation
        private set

    fun open(page: Int) {
        startPage = page
    }

    fun rotate(isLandscapeNow: Boolean) {
        orientation =
            if (isLandscapeNow) ScreenOrientation.Portrait else ScreenOrientation.Landscape
    }

    fun close() {
        startPage = null
        orientation = null
    }
}

@Composable
internal fun rememberListenModeCover(): ListenModeCover =
    ListenModeCover(
        startPage = rememberSaveable { mutableStateOf(null) },
        orientation = rememberSaveable { mutableStateOf(null) },
    )
