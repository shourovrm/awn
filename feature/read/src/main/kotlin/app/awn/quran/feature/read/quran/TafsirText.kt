package app.awn.quran.feature.read.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.feature.read.R

private const val COLLAPSED_LINES = 4

/**
 * The tafsir under an ayah: a small label, then the text. A text longer than [COLLAPSED_LINES]
 * lines shows its start with More, so one long commentary does not push the rest of the list away;
 * Less folds it again.
 */
@Composable
internal fun TafsirText(tafsir: AyahTafsir, scale: Float) {
    var isExpanded by remember(tafsir) { mutableStateOf(false) }
    // Set while the text is folded: once it is open the overflow is gone, but More stays.
    var isLong by remember(tafsir) { mutableStateOf(false) }
    val rangePrefix = tafsir.rangeLabel?.let { "$it  " }.orEmpty()
    Column(Modifier.padding(top = AwnSpacing.small)) {
        Text(
            text = stringResource(R.string.layer_tafsir),
            style = AwnTypography.caption,
            color = Awn.field.buttonFill,
        )
        Text(
            text = rangePrefix + tafsir.text,
            style = scaled(AwnTypography.body, scale),
            maxLines = if (isExpanded) Int.MAX_VALUE else COLLAPSED_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!isExpanded) isLong = it.hasVisualOverflow },
        )
        if (isLong || isExpanded) {
            Text(
                text = stringResource(if (isExpanded) R.string.tafsir_less else R.string.bar_more),
                style = AwnTypography.bodyStrong,
                color = Awn.field.buttonFill,
                modifier =
                    Modifier.clickable(role = Role.Button) { isExpanded = !isExpanded }
                        .padding(vertical = AwnSpacing.small),
            )
        }
    }
}
