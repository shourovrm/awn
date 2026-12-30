package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.KnownLetters

private const val LETTERS_PER_ROW = 8
private const val UNKNOWN_LETTER_ALPHA = 0.4f

@Composable
internal fun knownLettersTitle(letters: KnownLetters): String =
    stringResource(R.string.letters_known, letters.known.size, letters.all.size)

/** The whole alphabet from the right; the letters not learned yet are faint. */
@Composable
internal fun KnownLettersGrid(letters: KnownLetters) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        // The title above says how many are known; a screen reader skips the 29 single letters.
        Column(modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            letters.all.chunked(LETTERS_PER_ROW).forEach { row ->
                Row {
                    row.forEach { KnownLetter(it, it in letters.known, Modifier.weight(1f)) }
                    repeat(LETTERS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun KnownLetter(letter: String, isKnown: Boolean, modifier: Modifier) {
    val field = Awn.field
    ArabicText(
        text = letter,
        size = AwnTypography.title.fontSize,
        color =
            if (isKnown) field.content else field.mutedContent.copy(alpha = UNKNOWN_LETTER_ALPHA),
        modifier = modifier,
    )
}
