@file:Suppress(
    "MatchingDeclarationName",
) // The card's chrome: the mode enum and the bars that switch it.

package app.awn.quran.feature.duas.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.softFill
import app.awn.quran.feature.duas.R

/** The two ways to practise a dua; the text layers are chosen at the top, not here. */
internal enum class DuaCardMode(@StringRes val labelResource: Int, @DrawableRes val icon: Int) {
    Listen(R.string.duas_mode_listen, R.drawable.ic_duas_play),
    Recite(R.string.duas_mode_recite, R.drawable.ic_duas_mic),
}

/** The mode saved under [storedName]; null when none was open or the name is an old one. */
internal fun modeFromStoredName(storedName: String): DuaCardMode? =
    DuaCardMode.entries.firstOrNull { it.name == storedName }

/** Test tag of a mode button. */
internal fun modeTag(mode: DuaCardMode): String = "dua-mode-${mode.name}"

/** Listen and Recite side by side; the one whose controls are open has the accent. */
@Composable
internal fun DuaModeButtons(
    selected: DuaCardMode?,
    onSelect: (DuaCardMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val field = Awn.field
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium)) {
        DuaCardMode.entries.forEach { mode ->
            val isSelected = mode == selected
            val color = if (isSelected) field.buttonFill else field.content
            Row(
                modifier =
                    Modifier.weight(1f)
                        .heightIn(min = AwnSpacing.touchTarget)
                        .clip(AwnShapes.control)
                        .background(field.softFill)
                        .selectable(selected = isSelected, role = Role.Button) { onSelect(mode) }
                        .testTag(modeTag(mode)),
                horizontalArrangement =
                    Arrangement.spacedBy(AwnSpacing.small, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(mode.icon),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(AwnSpacing.iconSize),
                )
                Text(
                    text = stringResource(mode.labelResource),
                    style = if (isSelected) AwnTypography.bodyStrong else AwnTypography.body,
                    color = color,
                    maxLines = 1,
                )
            }
        }
    }
}
