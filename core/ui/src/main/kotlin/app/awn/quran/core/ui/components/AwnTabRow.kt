package app.awn.quran.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.core.ui.theme.mutedContent

/** Tabs of equal width over a list; the chosen one has the accent and a 2 dp line under it. */
@Composable
fun <T> AwnTabRow(
    tabs: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val field = Awn.field
    Row(
        modifier
            .fillMaxWidth()
            .background(field.background)
            .hairlineBottom(field.hairline)
            .selectableGroup(),
    ) {
        tabs.forEach { tab ->
            TabLabel(
                text = label(tab),
                isSelected = tab == selected,
                onClick = { onSelect(tab) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The same tabs, each as wide as its label, for a list too long to share the width equally. */
@Composable
fun <T> AwnScrollingTabRow(
    tabs: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val field = Awn.field
    Row(
        modifier
            .fillMaxWidth()
            .background(field.background)
            .hairlineBottom(field.hairline)
            .horizontalScroll(rememberScrollState())
            .selectableGroup(),
    ) {
        tabs.forEach { tab ->
            TabLabel(
                text = label(tab),
                isSelected = tab == selected,
                onClick = { onSelect(tab) },
                modifier = Modifier,
            )
        }
    }
}

@Composable
private fun TabLabel(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val field = Awn.field
    val accent = field.buttonFill
    val underline =
        if (isSelected) {
            Modifier.drawBehind {
                val thickness = 2.dp.toPx()
                val inset = AwnSpacing.medium.toPx()
                drawRect(
                    accent,
                    Offset(inset, size.height - thickness),
                    Size(size.width - 2 * inset, thickness),
                )
            }
        } else {
            Modifier
        }
    Box(
        modifier =
            modifier
                .heightIn(min = AwnSpacing.touchTarget)
                .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
                .then(underline),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style =
                AwnTypography.small.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                ),
            color = if (isSelected) accent else field.mutedContent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = AwnSpacing.screenMargin),
        )
    }
}
