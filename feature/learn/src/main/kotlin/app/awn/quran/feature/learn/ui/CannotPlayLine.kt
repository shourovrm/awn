package app.awn.quran.feature.learn.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.learn.R

/**
 * The line under a lesson play button whose last tap could not start a sound, drawn like the
 * tap-to-hear hint. The button shows it only while its last play failed: a play that works hides
 * it.
 */
@Composable
internal fun CannotPlayLine() {
    Text(
        text = stringResource(R.string.lesson_cannot_play),
        style = AwnTypography.small,
        color = Awn.field.mutedContent,
    )
}
