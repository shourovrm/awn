package app.awn.quran.feature.read.listenmode

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.ui.components.KeepScreenOn
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.ColourMode
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.read.R
import app.awn.quran.feature.read.ReadDependencies
import app.awn.quran.feature.read.localName
import kotlinx.coroutines.delay

private const val CONTROLS_SHOWN_MS = 3_000L

/** What listen mode needs from the rest of the app. */
class ListenModeSlots(
    /** The reader's audio bar: it asks about downloads and offers Play while nothing plays. */
    val audioBar: @Composable (page: Int) -> Unit,
    /** The sheet with the reciter, the repeats and the sleep timer. */
    val playOptions: @Composable (ayah: AyahRef, page: Int, onDismiss: () -> Unit) -> Unit,
    val onPlayFrom: (AyahRef) -> Unit,
    val colours: ColourMode,
    val onChooseColours: (ColourMode) -> Unit,
    val onOpenTranslations: () -> Unit,
)

/**
 * Listen mode: one ayah fills the screen and changes with the recitation, like a recitation video.
 * With no audio playing it starts from the first ayah of [page]. A tap shows the controls, and a
 * swipe moves by one ayah, in the direction the Mushaf turns.
 */
@Composable
fun ListenModeScreen(
    dependencies: ReadDependencies,
    slots: ListenModeSlots,
    page: Int,
    onRotate: (isLandscapeNow: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val viewModel: ListenModeViewModel =
        viewModel(factory = viewModelFactory { initializer { ListenModeViewModel(dependencies) } })
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Kept across a turn of the phone, which must not start the page again.
    var hasOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        viewModel.refreshTranslations()
        if (!hasOpened) viewModel.open(page, slots.onPlayFrom)
        hasOpened = true
    }
    BackHandler(onBack = onClose)
    HideSystemBars()
    KeepScreenOn(enabled = state.isPlaying || state.settings.keepScreenOn)
    ListenModeContent(state, viewModel, slots, onRotate, onClose)
}

@Composable
private fun ListenModeContent(
    state: ListenModeState,
    viewModel: ListenModeViewModel,
    slots: ListenModeSlots,
    onRotate: (isLandscapeNow: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    var areControlsShown by rememberSaveable { mutableStateOf(true) }
    var areChoicesOpen by rememberSaveable { mutableStateOf(false) }
    // Counts the presses, so that each one gives the controls their full time again.
    var presses by remember { mutableIntStateOf(0) }
    val timeout = controlsTimeout()
    LaunchedEffect(areControlsShown, state.isPlaying, presses) {
        if (areControlsShown && state.isPlaying) {
            delay(timeout)
            areControlsShown = false
        }
    }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    fun pressed(action: () -> Unit): () -> Unit = {
        presses++
        action()
    }
    val topActions =
        ListenModeTopActions(
            onClose = onClose,
            onToggleTranslation =
                pressed {
                    viewModel.updateSettings {
                        it.copy(showListenTranslation = !it.showListenTranslation)
                    }
                },
            onRotate = pressed { onRotate(isLandscape) },
            onOpenChoices = { areChoicesOpen = true },
        )
    val playActions =
        ListenModePlayActions(
            onTogglePlaying = pressed(viewModel::togglePlaying),
            onPrevious = pressed(viewModel::previous),
            onNext = pressed(viewModel::next),
            onGoToAyah = { ayah ->
                presses++
                slots.onPlayFrom(ayah)
            },
        )
    Box(
        Modifier.fillMaxSize()
            .background(Awn.field.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.listen_mode_show_controls),
                onClick = { areControlsShown = !areControlsShown },
            )
            .pointerInput(viewModel) {
                detectAyahSwipes(onNext = viewModel::next, onPrevious = viewModel::previous)
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        state.shown?.let { shown ->
            ListenAyahText(shown, state, Modifier.align(Alignment.Center))
        }
        ListenModeBars(state, topActions, playActions, slots.audioBar, areControlsShown)
    }
    if (areChoicesOpen) {
        ListenModeSheet(state, viewModel, slots, onDismiss = { areChoicesOpen = false })
    }
}

/** The controls over the ayah, or only its reference while they are hidden. */
@Composable
private fun BoxScope.ListenModeBars(
    state: ListenModeState,
    topActions: ListenModeTopActions,
    playActions: ListenModePlayActions,
    audioBar: @Composable (page: Int) -> Unit,
    areControlsShown: Boolean,
) {
    val isTopShown = areControlsShown || !state.hasAudio
    AnimatedVisibility(
        visible = isTopShown,
        modifier = Modifier.align(Alignment.TopCenter),
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        ListenModeTopBar(state, topActions)
    }
    if (!state.hasAudio) {
        Box(Modifier.align(Alignment.BottomCenter)) { audioBar(state.page) }
        return
    }
    AnimatedVisibility(
        visible = areControlsShown,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        ListenModePlayBar(state, playActions)
    }
    if (!areControlsShown) {
        Text(
            text = ayahReference(state),
            style = AwnTypography.small,
            color = Awn.field.mutedContent,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = AwnSpacing.small),
        )
    }
}

/** "Al-Baqarah 2:255" in the app language; empty until an ayah is shown. */
@Composable
internal fun ayahReference(state: ListenModeState): String {
    val ayah = state.shown?.ayah ?: return ""
    val surahName = state.chapter?.localName().orEmpty()
    return stringResource(R.string.listen_mode_reference, surahName, ayah.surah, ayah.ayah)
}

/** Three seconds, or longer for someone whose accessibility settings ask for more time. */
@Composable
private fun controlsTimeout(): Long =
    LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = CONTROLS_SHOWN_MS,
        containsControls = true,
    ) ?: CONTROLS_SHOWN_MS

/** A swipe to the right is the next ayah, as it is the next page of the Mushaf. */
private suspend fun PointerInputScope.detectAyahSwipes(
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    var dragged = 0f
    detectHorizontalDragGestures(
        onDragStart = { dragged = 0f },
        onDragEnd = {
            val threshold = AwnSpacing.giant.toPx()
            if (dragged > threshold) onNext()
            if (dragged < -threshold) onPrevious()
        },
    ) { change, amount ->
        change.consume()
        dragged += amount
    }
}

/** Hides the status and navigation bars while listen mode is open; a swipe from the edge peeks. */
@Composable
private fun HideSystemBars() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
