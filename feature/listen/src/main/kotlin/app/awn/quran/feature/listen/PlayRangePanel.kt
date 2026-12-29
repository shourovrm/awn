@file:Suppress("TooManyFunctions") // One composable per row of the panel.

package app.awn.quran.feature.listen

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.components.AwnChoiceRow
import app.awn.quran.core.ui.components.SettingsSwitchRow
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.player.PauseAfterAyah
import app.awn.quran.player.SleepTimer

/**
 * The play options: the reciter, a range from [ayah] to the last ayah of [page], the repeats, the
 * pause, the speed and the sleep timer, each a name with its value, then Play.
 */
@Composable
internal fun PlayRangePanel(
    feature: AudioFeature,
    ayah: AyahRef,
    page: Int,
    reciterName: String,
    onChooseReciter: () -> Unit,
    onPlayed: () -> Unit,
) {
    val viewModel: PlayRangeViewModel = viewModel(factory = feature.viewModelFactory)
    LaunchedEffect(ayah, page) { viewModel.load(ayah, page) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selection = state.selection ?: return
    Column(
        Modifier.verticalScroll(rememberScrollState())
            .padding(horizontal = AwnSpacing.screenMargin)
            .padding(bottom = AwnSpacing.medium),
    ) {
        ReciterRow(reciterName, onChooseReciter)
        RangeRows(selection, state.chapters, viewModel)
        RepeatRow(
            label = stringResource(R.string.panel_repeat_each),
            selected = state.options.repeatEachAyah,
            onSelect = viewModel::setRepeatEachAyah,
        )
        RepeatRow(
            label = stringResource(R.string.panel_repeat_range),
            selected = state.options.repeatRange,
            onSelect = viewModel::setRepeatRange,
        )
        MemorisationControls(state, viewModel)
        AwnChoiceRow(
            label = stringResource(R.string.panel_speed),
            options = SPEED_CHOICES,
            selected = state.options.speed,
            optionLabel = { stringResource(R.string.speed_value, formatSpeed(it)) },
            onSelect = viewModel::setSpeed,
        )
        AwnButton(
            label = stringResource(R.string.audio_play),
            onClick = {
                viewModel.play()
                onPlayed()
            },
            modifier = Modifier.fillMaxWidth().padding(top = AwnSpacing.small),
        )
    }
}

@Composable
private fun ReciterRow(reciterName: String, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = AwnSpacing.settingsRowShort)
                .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.audio_setting_reciter),
            style = AwnTypography.body,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = reciterName,
            style = AwnTypography.bodyStrong,
            color = Awn.field.buttonFill,
        )
    }
}

@Composable
private fun RangeRows(
    selection: RangeSelection,
    chapters: List<Chapter>,
    viewModel: PlayRangeViewModel,
) {
    RangeEnd(
        label = stringResource(R.string.panel_from),
        ayah = selection.from,
        chapters = chapters,
        onSurah = viewModel::setFromSurah,
        onAyah = viewModel::setFromAyah,
    )
    RangeEnd(
        label = stringResource(R.string.panel_to),
        ayah = selection.to,
        chapters = chapters,
        onSurah = viewModel::setToSurah,
        onAyah = viewModel::setToAyah,
    )
    SettingsSwitchRow(
        label = stringResource(R.string.panel_only_range),
        checked = selection.onlyRange,
        onCheckedChange = viewModel::setOnlyRange,
    )
}

/** One end of a range: its name, then the surah and the ayah, each opening a list. */
@Composable
internal fun RangeEnd(
    label: String,
    ayah: AyahRef,
    chapters: List<Chapter>,
    onSurah: (Int) -> Unit,
    onAyah: (Int) -> Unit,
) {
    val chapter = chapters.firstOrNull { it.number == ayah.surah }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = AwnTypography.body, modifier = Modifier.weight(1f))
        Picker(
            text = chapter?.nameSimple.orEmpty(),
            options = chapters.map { it.number to surahLabel(it) },
            onSelect = onSurah,
        )
        Picker(
            text = stringResource(R.string.panel_ayah_value, ayah.surah, ayah.ayah),
            options = (1..(chapter?.versesCount ?: 1)).map { it to it.toString() },
            onSelect = onAyah,
        )
    }
}

/** "1 Al-Fatihah": the surah number and its name, for the surah pickers. */
@Composable
private fun surahLabel(chapter: Chapter): String =
    stringResource(R.string.panel_surah_label, chapter.number, chapter.nameSimple)

/** A value in the accent colour that opens a menu of numbered [options] (value to label). */
@Composable
private fun Picker(text: String, options: List<Pair<Int, String>>, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            text = text,
            style = AwnTypography.bodyStrong,
            color = Awn.field.buttonFill,
            maxLines = 1,
            modifier =
                Modifier.defaultMinSize(AwnSpacing.touchTarget, AwnSpacing.settingsRowShort)
                    .clickable(role = Role.DropdownList) { open = true }
                    .wrapContentHeight(Alignment.CenterVertically)
                    .padding(start = AwnSpacing.small),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for ((value, optionLabel) in options) {
                DropdownMenuItem(
                    text = { Text(optionLabel, style = AwnTypography.body) },
                    onClick = {
                        open = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

@Composable
private fun RepeatRow(label: String, selected: Int, onSelect: (Int) -> Unit) {
    AwnChoiceRow(
        label = label,
        options = REPEAT_CHOICES,
        selected = selected,
        optionLabel = { repeatLabel(it) },
        onSelect = onSelect,
    )
}

/** Pause after each ayah, cumulative repeat and the sleep timer. */
@Composable
private fun MemorisationControls(state: PlayRangeState, viewModel: PlayRangeViewModel) {
    AwnChoiceRow(
        label = stringResource(R.string.panel_pause_after),
        options = PauseAfterAyah.entries,
        selected = state.options.pauseAfterAyah,
        optionLabel = { stringResource(pauseLabel(it)) },
        onSelect = viewModel::setPauseAfterAyah,
    )
    SettingsSwitchRow(
        label = stringResource(R.string.panel_cumulative),
        hint = stringResource(R.string.panel_cumulative_hint),
        checked = state.options.cumulative,
        onCheckedChange = viewModel::setCumulative,
    )
    AwnChoiceRow(
        label = stringResource(R.string.panel_sleep),
        options = SLEEP_TIMER_CHOICES,
        selected = state.sleepTimer,
        optionLabel = { sleepTimerLabel(it) },
        onSelect = viewModel::setSleepTimer,
    )
}

@StringRes
private fun pauseLabel(choice: PauseAfterAyah): Int =
    when (choice) {
        PauseAfterAyah.Off -> R.string.pause_off
        PauseAfterAyah.Once -> R.string.pause_once
        PauseAfterAyah.OneAndHalf -> R.string.pause_one_half
        PauseAfterAyah.Twice -> R.string.pause_twice
    }

@Composable
private fun sleepTimerLabel(timer: SleepTimer?): String =
    when (timer) {
        null -> stringResource(R.string.sleep_off)
        SleepTimer.EndOfAyah -> stringResource(R.string.sleep_end_ayah)
        SleepTimer.EndOfSurah -> stringResource(R.string.sleep_end_surah)
        is SleepTimer.Minutes ->
            pluralStringResource(R.plurals.sleep_minutes, timer.minutes, timer.minutes)
    }
