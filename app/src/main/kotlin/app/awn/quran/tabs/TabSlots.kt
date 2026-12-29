package app.awn.quran.tabs

import androidx.compose.runtime.Composable
import app.awn.quran.core.data.AyahRef

/** What a tab's content may ask the app to do. */
class TabActions(
    val openSettings: () -> Unit,
    /** Opens the Quran screen above the tabs at [page]; [ayah] is selected when given. */
    val openQuran: (page: Int, ayah: AyahRef?) -> Unit,
)

/**
 * The parts of the tabs that other features plug into. [hifzTab] draws the whole Hifz tab,
 * including its own top bar. [defaultTabSlots] builds the real one from the app's services.
 */
class TabSlots(val hifzTab: @Composable (TabActions) -> Unit)
