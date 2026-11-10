package app.awn.quran.feature.read.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnArabicFamily
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.feature.read.R

/**
 * The root of the tapped word, on the word card: its letters, and the count of Quran words that
 * share the root. A tap on the count opens the root page in Learn ([onOpenRoot]).
 */
@Composable
internal fun WordRootRows(root: WordRoot, onOpenRoot: () -> Unit) {
    val field = Awn.field
    Column(verticalArrangement = Arrangement.spacedBy(AwnSpacing.small)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.word_card_root),
                style = AwnTypography.body,
                color = field.onBar,
            )
            Text(
                text = root.letters,
                style = AwnTypography.lead,
                color = field.onBar,
                fontFamily = AwnArabicFamily,
            )
        }
        Text(
            text =
                pluralStringResource(
                    R.plurals.word_card_root_words,
                    root.quranWordCount,
                    root.quranWordCount,
                ),
            style = AwnTypography.bodyStrong,
            color = field.onBar,
            modifier =
                Modifier.defaultMinSize(minHeight = AwnSpacing.touchTarget)
                    .clickable(role = Role.Button, onClick = onOpenRoot),
        )
    }
}
