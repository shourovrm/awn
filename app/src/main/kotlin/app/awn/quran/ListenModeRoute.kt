package app.awn.quran

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.awn.quran.feature.listen.AudioBar
import app.awn.quran.feature.listen.PlayOptionsSheet
import app.awn.quran.feature.read.listenmode.ListenModeScreen
import app.awn.quran.feature.read.listenmode.ListenModeSlots
import app.awn.quran.services.AwnServices

/** The Quran screen in [content], with listen mode over it while [cover] is open. */
@Composable
internal fun ListenModeRoute(
    services: AwnServices,
    cover: ListenModeCover,
    pageColours: PageColours,
    onOpenTranslations: () -> Unit,
    content: @Composable () -> Unit,
) {
    val startPage = cover.startPage
    Box(Modifier.fillMaxSize()) {
        // A screen reader must not find the page under listen mode.
        Box(if (startPage == null) Modifier else Modifier.clearAndSetSemantics {}) { content() }
        if (startPage != null) {
            ListenModeScreen(
                dependencies = services.readDependencies,
                slots =
                    ListenModeSlots(
                        audioBar = { page -> AudioBar(services.audio, page) },
                        playOptions = { ayah, page, onDismiss ->
                            PlayOptionsSheet(services.audio, ayah, page, onDismiss)
                        },
                        onPlayFrom = services.audio.controller::playFrom,
                        colours = pageColours.current,
                        onChooseColours = pageColours.choose,
                        onOpenTranslations = {
                            cover.close()
                            onOpenTranslations()
                        },
                    ),
                page = startPage,
                onRotate = cover::rotate,
                onClose = cover::close,
            )
        }
    }
}
