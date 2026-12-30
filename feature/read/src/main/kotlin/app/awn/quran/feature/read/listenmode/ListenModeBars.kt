package app.awn.quran.feature.read.listenmode

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.read.R
import app.awn.quran.feature.read.ReadIconButton
import kotlin.math.roundToInt

/** What the buttons over the ayah do. */
internal class ListenModeTopActions(
    val onClose: () -> Unit,
    val onToggleTranslation: () -> Unit,
    val onRotate: () -> Unit,
    val onOpenChoices: () -> Unit,
)

/** What the controls under the ayah do. */
internal class ListenModePlayActions(
    val onTogglePlaying: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onGoToAyah: (AyahRef) -> Unit,
)

/** Close, the ayah and its reciter, then translation, rotate and the choices. */
@Composable
internal fun ListenModeTopBar(state: ListenModeState, actions: ListenModeTopActions) {
    val field = Awn.field
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(field.background)
                .padding(horizontal = AwnSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarIcon(UiR.drawable.ic_ui_close, R.string.listen_mode_close, actions.onClose)
        Column(Modifier.weight(1f).padding(horizontal = AwnSpacing.small)) {
            Text(
                text = ayahReference(state),
                style = AwnTypography.bodyStrong,
                color = field.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = state.reciterName,
                style = AwnTypography.small,
                color = field.mutedContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.installedTranslations.isNotEmpty()) {
            BarIcon(
                R.drawable.ic_read_translate,
                R.string.listen_mode_translation,
                actions.onToggleTranslation,
            )
        }
        BarIcon(R.drawable.ic_read_screen_rotation, R.string.bar_rotate, actions.onRotate)
        BarIcon(R.drawable.ic_read_more, R.string.bar_more, actions.onOpenChoices)
    }
}

/** The place in the surah, then previous, pause and next. */
@Composable
internal fun ListenModePlayBar(state: ListenModeState, actions: ListenModePlayActions) {
    val ayah = state.shown?.ayah ?: return
    val ayahCount = state.chapter?.versesCount ?: return
    Column(
        Modifier.fillMaxWidth()
            .background(Awn.field.background)
            .padding(horizontal = AwnSpacing.medium)
            .padding(bottom = AwnSpacing.medium),
    ) {
        if (ayahCount > 1) AyahSlider(ayah, ayahCount, actions.onGoToAyah)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.listen_mode_position, ayah.ayah, ayahCount),
                style = AwnTypography.small,
                color = Awn.field.mutedContent,
                modifier = Modifier.weight(1f),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarIcon(
                    R.drawable.ic_read_previous,
                    R.string.listen_mode_previous,
                    actions.onPrevious,
                )
                PlayPauseButton(state.isPlaying, actions.onTogglePlaying)
                BarIcon(R.drawable.ic_read_next, R.string.listen_mode_next, actions.onNext)
            }
            // As wide as the position, so the buttons stay in the middle.
            Box(Modifier.weight(1f))
        }
    }
}

/** Where [ayah] is in its surah. Letting go of the handle plays from the ayah it is on. */
@Composable
private fun AyahSlider(ayah: AyahRef, ayahCount: Int, onGoToAyah: (AyahRef) -> Unit) {
    val field = Awn.field
    // Set only while a finger moves the handle; the recitation moves it otherwise.
    var dragged by remember { mutableStateOf<Float?>(null) }
    val label = stringResource(R.string.listen_mode_go_to_ayah)
    val chosenAyah = (dragged ?: ayah.ayah.toFloat()).roundToInt()
    val position = stringResource(R.string.listen_mode_position, chosenAyah, ayahCount)
    Slider(
        value = dragged ?: ayah.ayah.toFloat(),
        onValueChange = { dragged = it },
        onValueChangeFinished = {
            dragged?.let { onGoToAyah(AyahRef(ayah.surah, it.roundToInt())) }
            dragged = null
        },
        valueRange = 1f..ayahCount.toFloat(),
        colors =
            SliderDefaults.colors(
                thumbColor = field.buttonFill,
                activeTrackColor = field.buttonFill,
                inactiveTrackColor = field.hairline,
            ),
        modifier =
            Modifier.semantics {
                contentDescription = label
                stateDescription = position
            },
    )
}

@Composable
private fun PlayPauseButton(isPlaying: Boolean, onClick: () -> Unit) {
    val icon = if (isPlaying) R.drawable.ic_read_pause else R.drawable.ic_read_play
    val label = if (isPlaying) R.string.listen_mode_pause else R.string.listen_mode_play
    Box(
        modifier =
            Modifier.size(AwnSpacing.giant)
                .clip(CircleShape)
                .background(Awn.field.buttonFill)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(label),
            tint = Awn.field.onButton,
            modifier = Modifier.size(AwnSpacing.extraLarge),
        )
    }
}

@Composable
private fun BarIcon(@DrawableRes icon: Int, label: Int, onClick: () -> Unit) {
    ReadIconButton(icon, stringResource(label), onClick, tint = Awn.field.content)
}
