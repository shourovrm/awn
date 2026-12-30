@file:Suppress("MatchingDeclarationName", "TooManyFunctions")

package app.awn.quran.feature.listen

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.ui.components.hairlineTop
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.core.ui.theme.softFill
import kotlinx.coroutines.launch

/** What the buttons of the audio bar do. */
@Suppress("LongParameterList") // One lambda per button.
internal class AudioBarActions(
    val onPlay: () -> Unit,
    val onPause: () -> Unit,
    val onStop: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onOpenOptions: () -> Unit,
    val onChooseStart: (StartChoice) -> Unit,
    val onDismissStartChoices: () -> Unit,
    val onDownload: () -> Unit,
    val onStream: () -> Unit,
    /** Starts reciting; null when the screen has no recite mode, which hides the microphone. */
    val onRecite: (() -> Unit)? = null,
    /** Opens listen mode; null hides its button. */
    val onListenMode: (() -> Unit)? = null,
)

/**
 * The audio bar for the `audioBar` slot of the Quran screen. Idle it has Play, the reciter and
 * Recite; while audio plays it has only playback: which ayah, previous, pause, next and close. The
 * name opens the options sheet, which holds the reciter, the range, the repeats, the speed and the
 * sleep timer.
 *
 * [page] is the page on screen; Play starts at its first ayah. [onRecite] gets the ayah to recite
 * from; when it is null there is no Recite button. [onListenMode] fills the screen with the ayah
 * being recited; when it is null the playing bar has no button for it.
 */
@Composable
fun AudioBar(
    feature: AudioFeature,
    page: Int,
    modifier: Modifier = Modifier,
    onRecite: ((AyahRef) -> Unit)? = null,
    onListenMode: (() -> Unit)? = null,
) {
    val viewModel: AudioBarViewModel = viewModel(factory = feature.viewModelFactory)
    LaunchedEffect(Unit) { viewModel.warmUp() }
    LaunchedEffect(page) { viewModel.showPage(page) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val startChoices by viewModel.startChoices.collectAsStateWithLifecycle()
    // Where the open options sheet starts its range; null while the sheet is closed.
    var optionsStart by remember { mutableStateOf<AyahRef?>(null) }

    val currentOnRecite by rememberUpdatedState(onRecite)
    val scope = rememberCoroutineScope()
    val canRecite = onRecite != null
    // One instance for the life of the view model, so a state change does not rebuild every button.
    val actions =
        remember(viewModel, canRecite, onListenMode) {
            AudioBarActions(
                onPlay = viewModel::play,
                onPause = viewModel::pause,
                onStop = viewModel::stop,
                onPrevious = viewModel::previous,
                onNext = viewModel::next,
                onOpenOptions = { scope.launch { optionsStart = viewModel.currentAyah() } },
                onChooseStart = viewModel::choose,
                onDismissStartChoices = viewModel::dismissStartChoices,
                onDownload = { viewModel.answerDownload(true) },
                onStream = { viewModel.answerDownload(false) },
                onRecite =
                    if (canRecite) {
                        {
                            scope.launch {
                                viewModel.currentAyah()?.let { ayah ->
                                    currentOnRecite?.invoke(ayah)
                                }
                            }
                        }
                    } else {
                        null
                    },
                onListenMode = onListenMode,
            )
        }
    AudioBarContent(state, startChoices, actions, modifier)

    optionsStart?.let { start ->
        PlayOptionsSheet(feature, start, page, onDismiss = { optionsStart = null })
    }
}

@Composable
internal fun AudioBarContent(
    state: AudioBarState,
    startChoices: List<StartChoice>,
    actions: AudioBarActions,
    modifier: Modifier = Modifier,
) {
    val field = Awn.field
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(field.background)
                .hairlineTop(field.hairline)
                .heightIn(min = AwnSpacing.giant)
                .padding(horizontal = AwnSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (state) {
            is AudioBarState.Idle -> IdleBar(state, startChoices, actions)
            is AudioBarState.Active -> ActiveBar(state, actions)
            is AudioBarState.Downloading -> DownloadingBar(state, actions)
            is AudioBarState.Confirm -> ConfirmBar(state, actions)
        }
    }
}

@Composable
private fun RowScope.IdleBar(
    state: AudioBarState.Idle,
    choices: List<StartChoice>,
    actions: AudioBarActions,
) {
    Box {
        IconAction(
            R.drawable.ic_listen_play,
            stringResource(R.string.audio_play),
            actions.onPlay,
        )
        StartFromMenu(choices, actions)
    }
    OptionsButton(title = idleText(state), detail = null, onClick = actions.onOpenOptions)
    ReciteButton(actions)
}

/**
 * What plays and by whom. The arrow after the title shows that a tap opens the play options, also
 * before the reciter names are loaded and after a failure, when the title is not a name.
 */
@Composable
private fun RowScope.OptionsButton(title: String, detail: String?, onClick: () -> Unit) {
    val field = Awn.field
    Column(
        modifier =
            Modifier.weight(1f)
                .heightIn(min = AwnSpacing.touchTarget)
                .clickable(
                    onClickLabel = stringResource(R.string.audio_options),
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = AwnSpacing.small),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = AwnTypography.bodyStrong,
                color = field.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            ListenIcon(
                icon = R.drawable.ic_listen_expand,
                description = stringResource(R.string.audio_options),
                tint = field.mutedContent,
            )
        }
        if (detail != null) {
            Text(
                text = detail,
                style = AwnTypography.small,
                color = field.mutedContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Recite, with its name beside the microphone; absent when the screen gives no recite action. */
@Composable
private fun ReciteButton(actions: AudioBarActions) {
    val onRecite = actions.onRecite ?: return
    val field = Awn.field
    Row(
        modifier =
            Modifier.heightIn(min = AwnSpacing.touchTarget)
                .clip(AwnShapes.control)
                .background(field.softFill)
                .clickable(role = Role.Button, onClick = onRecite)
                .padding(horizontal = AwnSpacing.medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        ListenIcon(R.drawable.ic_listen_mic, description = null)
        Text(
            text = stringResource(R.string.audio_recite),
            style = AwnTypography.body,
            color = field.content,
        )
    }
}

@Composable
private fun idleText(state: AudioBarState.Idle): String =
    when {
        state.problem != null -> problemText(state.problem)
        state.hasError -> stringResource(R.string.audio_error)
        else -> state.reciterName
    }

/**
 * "Download 3.2 MB?" with a Download and a Stream action, in place of the buttons. Without a known
 * size it reads "Download audio?".
 */
@Composable
private fun RowScope.ConfirmBar(state: AudioBarState.Confirm, actions: AudioBarActions) {
    val tint = Awn.field.content
    IconAction(
        R.drawable.ic_listen_close,
        stringResource(R.string.audio_cancel),
        actions.onStop,
        tint = tint,
    )
    val question =
        if (state.sizeBytes == null) {
            stringResource(R.string.audio_download_question_no_size)
        } else {
            val size = Formatter.formatShortFileSize(LocalContext.current, state.sizeBytes)
            stringResource(R.string.audio_download_question, size)
        }
    Text(
        text = question,
        style = AwnTypography.bodyStrong,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(horizontal = AwnSpacing.small),
    )
    BarTextAction(stringResource(R.string.audio_stream_action), actions.onStream, tint)
    BarTextAction(stringResource(R.string.audio_download_action), actions.onDownload, tint)
}

@Composable
private fun BarTextAction(
    label: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color,
) {
    Text(
        text = label,
        style = AwnTypography.bodyStrong,
        color = tint,
        modifier =
            Modifier.heightIn(min = AwnSpacing.touchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .wrapContentHeight(Alignment.CenterVertically)
                .padding(horizontal = AwnSpacing.small),
    )
}

@Composable
private fun StartFromMenu(choices: List<StartChoice>, actions: AudioBarActions) {
    DropdownMenu(
        expanded = choices.isNotEmpty(),
        onDismissRequest = actions.onDismissStartChoices,
    ) {
        Text(
            text = stringResource(R.string.audio_start_from),
            style = AwnTypography.small,
            modifier = Modifier.padding(horizontal = AwnSpacing.medium),
        )
        for (choice in choices) {
            DropdownMenuItem(
                text = {
                    Text(
                        text =
                            stringResource(
                                R.string.audio_start_choice,
                                choice.surahName,
                                choice.ayah.ayah,
                            ),
                        style = AwnTypography.body,
                    )
                },
                onClick = { actions.onChooseStart(choice) },
            )
        }
    }
}

@Composable
private fun RowScope.ActiveBar(state: AudioBarState.Active, actions: AudioBarActions) {
    OptionsButton(
        title =
            stringResource(
                R.string.audio_playing_ayah,
                state.surahName,
                state.ayah.surah,
                state.ayah.ayah,
            ),
        detail =
            state.step?.let {
                stringResource(R.string.audio_step_description, it.number, it.total)
            } ?: state.reciterName,
        onClick = actions.onOpenOptions,
    )
    IconAction(
        R.drawable.ic_listen_previous,
        stringResource(R.string.audio_previous),
        actions.onPrevious,
    )
    if (state.isPlaying) {
        IconAction(
            R.drawable.ic_listen_pause,
            stringResource(R.string.audio_pause),
            actions.onPause,
        )
    } else {
        IconAction(
            R.drawable.ic_listen_play,
            stringResource(R.string.audio_play),
            actions.onPlay,
        )
    }
    IconAction(
        R.drawable.ic_listen_next,
        stringResource(R.string.audio_next),
        actions.onNext,
    )
    actions.onListenMode?.let { onListenMode ->
        IconAction(
            R.drawable.ic_listen_full_screen,
            stringResource(R.string.audio_listen_mode),
            onListenMode,
        )
    }
    IconAction(
        R.drawable.ic_listen_close,
        stringResource(R.string.audio_stop),
        actions.onStop,
    )
}

@Composable
private fun RowScope.DownloadingBar(state: AudioBarState.Downloading, actions: AudioBarActions) {
    val tint = Awn.field.content
    IconAction(
        R.drawable.ic_listen_close,
        stringResource(R.string.audio_cancel),
        actions.onStop,
        tint = tint,
    )
    Column(
        modifier =
            Modifier.weight(1f).padding(horizontal = AwnSpacing.small, vertical = AwnSpacing.small),
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        Text(
            text = stringResource(R.string.audio_downloading),
            style = AwnTypography.bodyStrong,
            color = tint,
        )
        val fraction = state.totalBytes?.takeIf { it > 0L }?.let { state.doneBytes.toFloat() / it }
        ProgressTrack(fraction?.coerceIn(0f, 1f), tint)
        val total = state.totalBytes
        if (total != null) {
            val (done, all) = progressSizes(LocalContext.current, state.doneBytes, total)
            Text(
                text = stringResource(R.string.downloads_size_progress, done, all),
                style = AwnTypography.small,
                color = tint,
            )
        }
    }
}

/** The play options in a bottom sheet over the page; the range they offer begins at [start]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayOptionsSheet(
    feature: AudioFeature,
    start: AyahRef,
    page: Int,
    onDismiss: () -> Unit,
) {
    val viewModel: AudioBarViewModel = viewModel(factory = feature.viewModelFactory)
    val reciterName by viewModel.reciterName.collectAsStateWithLifecycle()
    var isChoosingReciter by rememberSaveable { mutableStateOf(false) }
    val field = Awn.field
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = field.barBackground,
        contentColor = field.onBar,
    ) {
        PlayRangePanel(
            feature = feature,
            ayah = start,
            page = page,
            reciterName = reciterName,
            onChooseReciter = { isChoosingReciter = true },
            onPlayed = onDismiss,
        )
    }
    if (isChoosingReciter) {
        ReciterSheet(feature, page, onDismiss = { isChoosingReciter = false })
    }
}
