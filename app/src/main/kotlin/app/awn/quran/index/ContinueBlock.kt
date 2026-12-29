package app.awn.quran.index

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import app.awn.quran.R
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.quranfont.QuranAyahText
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import java.text.NumberFormat

/**
 * Where the user stopped: the first line of the page read last (page 1 before anything was read),
 * then its surah and page and the words that say a tap opens it.
 */
@Composable
internal fun ContinueBlock(
    reading: ContinueReading,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val field = Awn.field
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = AwnSpacing.screenMargin)
                .padding(bottom = AwnSpacing.medium),
    ) {
        reading.firstWord?.let { FirstLine(it) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
        ) {
            Text(
                text =
                    stringResource(
                        R.string.continue_detail,
                        reading.chapter.nameSimple,
                        NumberFormat.getIntegerInstance().format(reading.page),
                    ),
                style = AwnTypography.body,
                color = field.content,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = continueLabel(reading),
                style = AwnTypography.small.copy(fontWeight = FontWeight.SemiBold),
                color = field.buttonFill,
            )
        }
    }
}

@Composable
internal fun continueLabel(reading: ContinueReading): String =
    stringResource(if (reading.isStart) R.string.continue_start else R.string.continue_reading)

/**
 * The first line of the page in the user's print, from its first word to the end of that ayah. The
 * flow keeps whole words only, so the one line ends at a word.
 */
@Composable
private fun FirstLine(firstWord: WordKey) {
    QuranAyahText(
        ayah = AyahRef(firstWord.surah, firstWord.ayah),
        modifier = Modifier.fillMaxWidth(),
        style = AwnTypography.quran,
        color = Awn.field.content,
        wordRange = firstWord.wordPosition..Int.MAX_VALUE,
        showEndMarker = false,
        maxLines = 1,
    )
}
