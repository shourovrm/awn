package app.awn.quran.feature.learn

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import app.awn.quran.core.data.WordRoot
import app.awn.quran.feature.learn.ui.LearnRoute

/** True for a root page that the Quran screen opened: Back from it returns to that screen. */
internal fun isRootPageFromQuran(route: LearnRoute?, hasQuranBack: Boolean): Boolean =
    route is LearnRoute.RootPage && route.from == null && hasQuranBack

/** Opens the root page of [request] when :app asks for it, then tells :app it has been shown. */
@Composable
internal fun RootPageRequest(
    request: WordRoot?,
    routeState: MutableState<LearnRoute?>,
    onHandled: () -> Unit,
) {
    LaunchedEffect(request) {
        if (request != null) {
            routeState.value = LearnRoute.RootPage(request)
            onHandled()
        }
    }
}
