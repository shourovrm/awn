package app.awn.quran.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.bandFill
import app.awn.quran.core.ui.theme.mutedContent
import java.text.NumberFormat

private const val DETAIL_MAX_LINES = 2

/**
 * The one row every list uses: [title], a muted [detail] under it, a muted [end] such as a page
 * number, and a muted [number] at the start where the order of the list has a meaning.
 */
@Composable
fun AwnListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    end: String? = null,
    number: Int? = null,
) {
    val field = Awn.field
    val minimumHeight =
        if (detail == null) AwnSpacing.settingsRowShort else AwnSpacing.settingsRowTall
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = minimumHeight)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = AwnSpacing.screenMargin, vertical = AwnSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        if (number != null) {
            Text(
                text = NumberFormat.getIntegerInstance().format(number),
                style = AwnTypography.body.copy(textAlign = TextAlign.Center),
                color = field.mutedContent,
                maxLines = 1,
                modifier = Modifier.widthIn(min = AwnSpacing.listNumberWidth),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(text = title, style = AwnTypography.body, color = field.content)
            if (detail != null) {
                Text(
                    text = detail,
                    style = AwnTypography.small,
                    color = field.mutedContent,
                    maxLines = DETAIL_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (end != null) {
            Text(text = end, style = AwnTypography.small, color = field.mutedContent)
        }
    }
}

/** The quiet band that divides a list, with an optional [end] such as the page a juz starts on. */
@Composable
fun AwnListBand(title: String, modifier: Modifier = Modifier, end: String? = null) {
    val field = Awn.field
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(field.bandFill)
                .heightIn(min = AwnSpacing.listBandHeight)
                .padding(horizontal = AwnSpacing.screenMargin),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        Text(
            text = title,
            style = AwnTypography.small,
            color = field.mutedContent,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (end != null) {
            Text(text = end, style = AwnTypography.small, color = field.mutedContent)
        }
    }
}
