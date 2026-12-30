package app.awn.quran.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/** Keeps the screen lit while this is in the composition and [enabled] is true. */
@Composable
fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        val before = view.keepScreenOn
        view.keepScreenOn = enabled
        // Back to what it was, so a screen drawn over another one does not change that one's flag.
        onDispose { view.keepScreenOn = before }
    }
}
