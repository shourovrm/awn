package app.awn.quran.feature.read.quran

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.components.hairlineTop
import app.awn.quran.core.ui.components.translationNameWithNote
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.read.R
import app.awn.quran.feature.read.ReadIconButton
import app.awn.quran.feature.read.localName
import app.awn.quran.feature.read.page.AyahRange

/**
 * The sheet that rises over the lower part of the page for the selected ayahs: which ayah it is,
 * its translations, and what can be done with it. The page above stays in use, so a tap there or
 * Back closes the sheet. [block] is null for a range, which has no single translation.
 */
@Composable
internal fun AyahSheet(
    range: AyahRange,
    chapter: Chapter?,
    block: AyahBlock?,
    translationScale: Float,
    isBookmarked: Boolean,
    playMode: PlayButtonMode,
    actions: AyahSheetActions,
    modifier: Modifier = Modifier,
) {
    val field = Awn.field
    Column(
        modifier
            .fillMaxWidth()
            .background(field.background)
            .hairlineTop(field.hairline)
            .navigationBarsPadding(),
    ) {
        AyahSheetHeader(range, chapter, actions)
        val translations = block?.translations.orEmpty()
        if (translations.isNotEmpty()) {
            Column(
                modifier =
                    Modifier.weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = AwnSpacing.screenMargin)
                        .padding(bottom = AwnSpacing.small),
                verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
            ) {
                translations.forEach { translation ->
                    Text(
                        text = translation.text,
                        style = scaled(AwnTypography.body, translationScale),
                        color = field.content,
                    )
                    Text(
                        text = translationNameWithNote(translation.name, translation.packId),
                        style = AwnTypography.small,
                        color = field.mutedContent,
                    )
                }
            }
        }
        AyahSheetButtons(isBookmarked, playMode, actions)
    }
}

/** What the ayah sheet's buttons do with the selected ayahs. */
internal class AyahSheetActions(
    /** Moves the selection by one ayah: 1 for the next, -1 for the previous. */
    val onMove: (Int) -> Unit,
    val onPlay: () -> Unit,
    val onRecite: () -> Unit,
    val onBookmark: () -> Unit,
    val onCopy: () -> Unit,
    val onShare: () -> Unit,
)

@Composable
private fun AyahSheetHeader(range: AyahRange, chapter: Chapter?, actions: AyahSheetActions) {
    val first = range.first
    val firstTitle =
        stringResource(
            R.string.ayah_title,
            chapter?.localName().orEmpty(),
            first.surah,
            first.ayah,
        )
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = AwnSpacing.screenMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                if (range.isSingle) {
                    firstTitle
                } else {
                    stringResource(
                        R.string.ayah_range_title,
                        firstTitle,
                        range.last.surah,
                        range.last.ayah,
                    )
                },
            style = AwnTypography.bodyStrong,
            color = Awn.field.content,
            modifier = Modifier.weight(1f),
        )
        ReadIconButton(
            iconRes = R.drawable.ic_read_ayah_previous,
            description = stringResource(R.string.panel_previous_ayah),
            onClick = { actions.onMove(-1) },
            tint = Awn.field.content,
        )
        ReadIconButton(
            iconRes = R.drawable.ic_read_ayah_next,
            description = stringResource(R.string.panel_next_ayah),
            onClick = { actions.onMove(1) },
            tint = Awn.field.content,
        )
    }
}

/** The named actions; at a large font size they wrap to a second row instead of being cut off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AyahSheetButtons(
    isBookmarked: Boolean,
    playMode: PlayButtonMode,
    actions: AyahSheetActions,
) {
    FlowRow(
        modifier =
            Modifier.fillMaxWidth()
                .hairlineTop(Awn.field.hairline)
                .padding(vertical = AwnSpacing.small),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        SheetButton(
            icon =
                if (playMode == PlayButtonMode.Pause) R.drawable.ic_read_pause
                else R.drawable.ic_read_play,
            label = playLabel(playMode),
            onClick = actions.onPlay,
        )
        SheetButton(R.drawable.ic_read_recite, R.string.ayah_recite, actions.onRecite)
        SheetButton(
            icon =
                if (isBookmarked) R.drawable.ic_read_bookmark_filled
                else R.drawable.ic_read_bookmark,
            label = R.string.ayah_bookmark,
            onClick = actions.onBookmark,
            modifier = Modifier.semantics { selected = isBookmarked },
        )
        SheetButton(R.drawable.ic_read_copy, R.string.ayah_copy, actions.onCopy)
        SheetButton(UiR.drawable.ic_ui_share, R.string.ayah_share, actions.onShare)
    }
}

@Composable
private fun SheetButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .widthIn(min = AwnSpacing.huge)
                .heightIn(min = AwnSpacing.huge)
                .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = Awn.field.content,
            modifier = Modifier.size(AwnSpacing.iconSize),
        )
        Text(
            text = stringResource(label),
            style = AwnTypography.caption,
            color = Awn.field.content,
        )
    }
}

@StringRes
private fun playLabel(mode: PlayButtonMode): Int =
    when (mode) {
        PlayButtonMode.Play -> R.string.ayah_play
        PlayButtonMode.Pause -> R.string.ayah_pause
        PlayButtonMode.Resume -> R.string.ayah_resume
    }
