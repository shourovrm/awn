package app.awn.quran.feature.read.quran

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnField
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.ColourMode
import app.awn.quran.core.ui.theme.awnFieldColors
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.core.ui.theme.mutedContent

private const val SWATCH_LETTER = "ع"

/** The four palettes, each drawn in its own colours, so a choice is seen before it is made. */
@Composable
internal fun ColourSwatches(selected: ColourMode, onChoose: (ColourMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = AwnSpacing.screenMargin),
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        ColourMode.entries.forEach { mode ->
            ColourSwatch(
                mode = mode,
                isSelected = mode == selected,
                onChoose = { onChoose(mode) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ColourSwatch(
    mode: ColourMode,
    isSelected: Boolean,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val field = Awn.field
    val palette = awnFieldColors(AwnField.Paper, mode)
    Column(
        modifier =
            modifier.selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = onChoose,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = AwnSpacing.touchTarget)
                    .background(palette.background, AwnShapes.control)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) field.buttonFill else field.hairline,
                        shape = AwnShapes.control,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = SWATCH_LETTER, style = AwnTypography.lead, color = palette.content)
        }
        Text(
            text = stringResource(colourName(mode)),
            style = AwnTypography.small,
            color = if (isSelected) field.onBar else field.mutedContent,
        )
    }
}

@StringRes
private fun colourName(mode: ColourMode): Int =
    when (mode) {
        ColourMode.Awn -> UiR.string.colours_cream
        ColourMode.Light -> UiR.string.colours_white
        ColourMode.Dark -> UiR.string.colours_dark
        ColourMode.Black -> UiR.string.colours_black
    }
