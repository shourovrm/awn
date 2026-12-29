package app.awn.quran

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.awn.quran.core.ui.theme.ColourMode
import app.awn.quran.core.ui.theme.ColourSettings
import kotlinx.coroutines.launch

/** The palette on screen now, and [choose] to change it from the Quran screen's More sheet. */
class PageColours(val current: ColourMode, val choose: (ColourMode) -> Unit)

@Composable
fun rememberPageColours(preferences: AppPreferences): PageColours {
    val settings by preferences.colourSettings.collectAsStateWithLifecycle(ColourSettings())
    val deviceIsDark = isSystemInDarkTheme()
    val scope = rememberCoroutineScope()
    return PageColours(
        current = settings.resolve(deviceIsDark),
        choose = { mode ->
            scope.launch { preferences.updateColourSettings { it.choosing(mode, deviceIsDark) } }
        },
    )
}
