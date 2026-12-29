package app.awn.quran.feature.read.quran

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.feature.read.R
import app.awn.quran.feature.read.ReadIconButton

/**
 * The control that brings the reader back to the playing ayah. It shows while audio plays and the
 * reader is elsewhere; pressing it also turns following back on.
 */
@Composable
internal fun BackToPlayingButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val field = Awn.field
    ReadIconButton(
        iconRes = R.drawable.ic_read_playing_ayah,
        description = stringResource(R.string.action_go_to_playing_ayah),
        onClick = onClick,
        modifier =
            modifier
                .shadow(AwnSpacing.small, AwnShapes.control)
                .background(field.barBackground, AwnShapes.control),
        tint = field.onBar,
    )
}
