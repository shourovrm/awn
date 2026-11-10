package app.awn.quran.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDirection
import app.awn.quran.R
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography

/**
 * The root row of a search for letters that are a root: "Root" and the root's letters, then how
 * many words of the Quran carry it. A tap opens the root page.
 */
@Composable
internal fun RootResultRow(root: SearchRoot, onClick: () -> Unit) {
    val field = Awn.field
    val count = root.root.quranWordCount
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = AwnSpacing.huge)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = AwnSpacing.screenMargin, vertical = AwnSpacing.small),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.search_root_label),
                style = AwnTypography.body,
                color = field.content,
            )
            Text(
                text = root.root.letters,
                style =
                    AwnTypography.body.copy(
                        fontFamily = AwnTypography.quran.fontFamily,
                        textDirection = TextDirection.Rtl,
                    ),
                color = field.content,
            )
        }
        Text(
            text = pluralStringResource(R.plurals.search_root_words, count, count),
            style = AwnTypography.small,
            color = field.content,
        )
    }
}
