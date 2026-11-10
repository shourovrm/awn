package app.awn.quran.feature.hifz.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.components.AwnConfirmDialog
import app.awn.quran.core.ui.components.SettingsLinkRow
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.feature.hifz.R
import app.awn.quran.feature.hifz.method.PageLayoutFamily

/**
 * The Mushaf the plan follows. When the reader shows another one, a row offers to move the plan to
 * it; [onMove] runs after the user confirms.
 */
@Composable
internal fun MushafSection(
    printLayout: PageLayoutFamily,
    readerLayout: PageLayoutFamily,
    onMove: (PageLayoutFamily) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isConfirming by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(horizontal = AwnSpacing.screenMargin)) {
        Heading(stringResource(R.string.hifz_mushaf), Modifier.padding(top = AwnSpacing.medium))
        Text(
            text = mushafName(printLayout),
            style = AwnTypography.body,
            color = Awn.field.content,
        )
        if (readerLayout != printLayout) {
            SettingsLinkRow(
                label = stringResource(R.string.hifz_change_mushaf),
                value = mushafName(readerLayout),
                onClick = { isConfirming = true },
            )
        }
    }
    if (isConfirming) {
        AwnConfirmDialog(
            title = stringResource(R.string.hifz_change_mushaf_title),
            message = stringResource(R.string.hifz_change_mushaf_message),
            confirmLabel = stringResource(R.string.hifz_change_mushaf_confirm),
            dismissLabel = stringResource(R.string.hifz_cancel),
            onConfirm = {
                isConfirming = false
                onMove(readerLayout)
            },
            onDismiss = { isConfirming = false },
        )
    }
}

@Composable
private fun mushafName(family: PageLayoutFamily): String =
    stringResource(
        when (family) {
            PageLayoutFamily.Madani1421 -> R.string.hifz_mushaf_madinah_1421
            PageLayoutFamily.Madani1405 -> R.string.hifz_mushaf_madinah_1405
            PageLayoutFamily.IndoPak15Lines -> R.string.hifz_mushaf_indopak
        },
    )
