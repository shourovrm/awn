package app.awn.quran.feature.read.listenmode

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.components.SettingsSwitchRow
import app.awn.quran.core.ui.components.translationNameWithNote
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.feature.read.R
import app.awn.quran.feature.read.quran.ColourSwatches
import app.awn.quran.feature.read.quran.SheetDivider
import app.awn.quran.feature.read.quran.SheetLink
import app.awn.quran.feature.read.quran.TextSizeRow
import app.awn.quran.feature.read.quran.layerLabel
import app.awn.quran.feature.read.settings.TextLayer
import app.awn.quran.feature.read.settings.TextScale
import app.awn.quran.feature.read.settings.statusText

/** The choices of listen mode: colours, sizes, translation, and the play options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ListenModeSheet(
    state: ListenModeState,
    viewModel: ListenModeViewModel,
    slots: ListenModeSlots,
    onDismiss: () -> Unit,
) {
    var arePlayOptionsOpen by rememberSaveable { mutableStateOf(false) }
    val ayah = state.shown?.ayah
    if (arePlayOptionsOpen && ayah != null) {
        slots.playOptions(ayah, state.page, onDismiss)
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Awn.field.barBackground,
        contentColor = Awn.field.onBar,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding(),
        ) {
            ColourSwatches(slots.colours, slots.onChooseColours)
            Column(
                Modifier.padding(horizontal = AwnSpacing.screenMargin, vertical = AwnSpacing.small),
            ) {
                LayerSizeRow(TextLayer.Arabic, state, viewModel)
                if (state.translation != null) {
                    LayerSizeRow(TextLayer.Translation, state, viewModel)
                }
            }
            SheetDivider()
            Column(Modifier.padding(horizontal = AwnSpacing.screenMargin)) {
                TranslationRows(state, viewModel)
                ColourWordRow(state, viewModel::colourRecitedWord)
            }
            if (state.installedTranslations.isEmpty()) {
                SheetLink(
                    R.string.listen_mode_get_translation,
                    R.drawable.ic_read_translate,
                    slots.onOpenTranslations,
                )
            }
            SheetLink(R.string.listen_mode_play_options, R.drawable.ic_read_play) {
                arePlayOptionsOpen = true
            }
        }
    }
}

@Composable
private fun LayerSizeRow(
    layer: TextLayer,
    state: ListenModeState,
    viewModel: ListenModeViewModel,
) {
    val step = state.settings.stepOf(layer)
    TextSizeRow(
        label = stringResource(layerLabel(layer)),
        step = step,
        lastStep = TextScale.STEP_COUNT - 1,
        scale = TextScale.scaleOf(step),
        onStepChange = { newStep ->
            viewModel.updateSettings { it.withStepMoved(layer, newStep - step) }
        },
    )
}

/**
 * Colours the word being recited. The row is missing for a reciter without word timings, and says
 * how big their download is while they are not on the phone.
 */
@Composable
private fun ColourWordRow(state: ListenModeState, onChange: (Boolean) -> Unit) {
    val timings = state.wordTimings ?: return
    val isReady = timings.item.isInstalled
    SettingsSwitchRow(
        label = stringResource(R.string.listen_mode_colour_word),
        checked = state.settings.colourRecitedWord && (isReady || timings.isBusy),
        onCheckedChange = onChange,
        hint = if (isReady) null else statusText(timings),
    )
}

/** One switch per translation on the phone; one shows at a time, and none leaves the Arabic. */
@Composable
private fun TranslationRows(state: ListenModeState, viewModel: ListenModeViewModel) {
    state.installedTranslations.forEach { translation ->
        SettingsSwitchRow(
            label = translationNameWithNote(translation.name, translation.id.id),
            checked = translation.id == state.translation,
            onCheckedChange = { isOn ->
                viewModel.updateSettings {
                    it.copy(
                        showListenTranslation = isOn,
                        listenTranslation = translation.id,
                    )
                }
            },
        )
    }
}
