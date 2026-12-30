package app.awn.quran.feature.read.quran

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.awn.quran.core.ui.components.SettingsSwitchRow
import app.awn.quran.core.ui.components.translationNameWithNote
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.ColourMode
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.feature.read.R
import app.awn.quran.feature.read.settings.PageView
import app.awn.quran.feature.read.settings.TextLayer
import app.awn.quran.feature.read.settings.TextScale
import app.awn.quran.feature.read.settings.wordByWordMenuLabel
import kotlin.math.roundToInt

private const val PERCENT = 100
private val SIZE_LABEL_WIDTH = AwnSpacing.giant * 2

/**
 * Everything that changes how the page looks, then the places to go from it: the colours, the text
 * size, what the line-by-line view shows, and the links.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoreSheet(state: QuranUiState, colours: ColourMode, actions: TopBarActions) {
    val field = Awn.field
    ModalBottomSheet(
        onDismissRequest = actions.onDismissPopup,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = field.barBackground,
        contentColor = field.onBar,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding(),
        ) {
            ColourSwatches(colours, actions.onChooseColours)
            TextSizeRows(state, actions)
            SheetDivider()
            Column(Modifier.padding(horizontal = AwnSpacing.screenMargin)) {
                if (state.settings.pageView == PageView.LineByLine) LayerRows(state, actions)
                actions.onToggleMyWords?.let { onToggle ->
                    LayerRow(
                        label = stringResource(R.string.menu_show_my_words),
                        isShown = state.settings.showMyWords,
                        onToggle = onToggle,
                    )
                }
            }
            SheetLinks(actions)
        }
    }
}

@Composable
internal fun SheetDivider() {
    HorizontalDivider(thickness = 1.dp, color = Awn.field.hairline)
}

/** The Mushaf has one size; the line-by-line view has one for each layer it shows. */
@Composable
private fun TextSizeRows(state: QuranUiState, actions: TopBarActions) {
    val settings = state.settings
    Column(
        Modifier.padding(horizontal = AwnSpacing.screenMargin, vertical = AwnSpacing.small),
    ) {
        if (settings.pageView == PageView.Mushaf) {
            TextSizeRow(
                label = stringResource(R.string.bar_text_size),
                step = settings.mushafSizeStep,
                lastStep = TextScale.MUSHAF_LAST_STEP,
                scale = settings.mushafScale,
                onStepChange = { actions.onMushafSizeChange(it - settings.mushafSizeStep) },
            )
        } else {
            settings.visibleLayers.forEach { layer ->
                val step = settings.stepOf(layer)
                TextSizeRow(
                    label = stringResource(layerLabel(layer)),
                    step = step,
                    lastStep = TextScale.STEP_COUNT - 1,
                    scale = TextScale.scaleOf(step),
                    onStepChange = { actions.onTextSizeChange(layer, it - step) },
                )
            }
        }
    }
}

@Composable
internal fun TextSizeRow(
    label: String,
    step: Int,
    lastStep: Int,
    scale: Float,
    onStepChange: (Int) -> Unit,
) {
    val field = Awn.field
    val percent = stringResource(R.string.size_percent, (scale * PERCENT).roundToInt())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = AwnTypography.body,
            color = field.onBar,
            modifier = Modifier.width(SIZE_LABEL_WIDTH),
        )
        Slider(
            value = step.toFloat(),
            onValueChange = { value ->
                val newStep = value.roundToInt()
                if (newStep != step) onStepChange(newStep)
            },
            valueRange = 0f..lastStep.toFloat(),
            steps = lastStep - 1,
            colors =
                SliderDefaults.colors(
                    thumbColor = field.buttonFill,
                    activeTrackColor = field.buttonFill,
                    inactiveTrackColor = field.hairline,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
            modifier =
                Modifier.weight(1f).semantics {
                    contentDescription = label
                    stateDescription = percent
                },
        )
    }
}

internal fun layerLabel(layer: TextLayer): Int =
    when (layer) {
        TextLayer.Arabic -> R.string.layer_arabic
        TextLayer.Translation -> R.string.setting_translations
        TextLayer.Transliteration -> R.string.setting_transliteration
        TextLayer.WordByWord -> R.string.setting_word_by_word
    }

/** One switch per layer: Arabic, each translation on the phone, tafsir, and the word layers. */
@Composable
private fun LayerRows(state: QuranUiState, actions: TopBarActions) {
    val settings = state.settings
    LayerRow(
        label = stringResource(layerLabel(TextLayer.Arabic)),
        isShown = settings.showArabic,
        onToggle = { actions.onToggleLayer(TextLayer.Arabic) },
    )
    state.installedTranslations.forEach { translation ->
        LayerRow(
            label = translationNameWithNote(translation.name, translation.id.id),
            isShown = translation.id in settings.translations,
            onToggle = { actions.onToggleTranslation(translation.id) },
        )
    }
    TafsirRows(state, actions)
    LayerRow(
        label = stringResource(layerLabel(TextLayer.Transliteration)),
        isShown = settings.showTransliteration,
        onToggle = { actions.onToggleLayer(TextLayer.Transliteration) },
    )
    LayerRow(
        label =
            wordByWordMenuLabel(
                baseLabel = stringResource(layerLabel(TextLayer.WordByWord)),
                languageCode = state.wordLanguageShown,
                appLocale = LocalConfiguration.current.locales[0],
            ),
        isShown = settings.showWordByWord,
        onToggle = { actions.onToggleLayer(TextLayer.WordByWord) },
    )
}

/**
 * The tafsir rows: one per tafsir on the phone. With none on the phone the single row leads to the
 * tafsir downloads, as a translation is downloaded from its list.
 */
@Composable
private fun TafsirRows(state: QuranUiState, actions: TopBarActions) {
    if (state.installedTafsirs.isEmpty()) {
        LayerRow(
            label = stringResource(R.string.layer_tafsir),
            isShown = false,
            onToggle = actions.onOpenTafsirDownloads,
        )
        return
    }
    state.installedTafsirs.forEach { tafsir ->
        LayerRow(
            label = tafsir.name,
            isShown = state.settings.tafsir == tafsir.id,
            onToggle = { actions.onToggleTafsir(tafsir.id) },
        )
    }
}

@Composable
private fun LayerRow(label: String, isShown: Boolean, onToggle: () -> Unit) {
    SettingsSwitchRow(label = label, checked = isShown, onCheckedChange = { onToggle() })
}

@Composable
private fun SheetLinks(actions: TopBarActions) {
    actions.onListenMode?.let {
        SheetLink(R.string.listen_mode, R.drawable.ic_read_listen_mode, it)
    }
    SheetLink(R.string.menu_go_to_page, R.drawable.ic_read_go_to_page, actions.onGoToPage)
    SheetLink(R.string.menu_search, R.drawable.ic_read_search, actions.onSearch)
    actions.onWordsOnPage?.let {
        SheetLink(R.string.menu_words_on_page, R.drawable.ic_read_learn, it)
    }
    SheetLink(R.string.bar_rotate, R.drawable.ic_read_screen_rotation, actions.onRotate)
    SheetLink(R.string.menu_settings, R.drawable.ic_read_settings, actions.onSettings)
}

@Composable
internal fun SheetLink(@StringRes label: Int, @DrawableRes icon: Int, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = AwnSpacing.settingsRowShort)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = AwnSpacing.screenMargin),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = Awn.field.onBar,
            modifier = Modifier.size(AwnSpacing.iconSize),
        )
        Text(text = stringResource(label), style = AwnTypography.body, color = Awn.field.onBar)
    }
}
