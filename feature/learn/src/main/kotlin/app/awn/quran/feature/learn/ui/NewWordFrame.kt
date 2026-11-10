package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.softFill
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.session.SessionFrame

/** The first screen of a new word: its meaning, the same-root card, and the ayahs it is in. */
@Composable
internal fun NewWordFrame(frame: SessionFrame.NewWord, actions: SessionActions) {
    BodyWithBottom(
        bottom = {
            Column(verticalArrangement = Arrangement.spacedBy(AwnSpacing.small)) {
                AwnButton(
                    label = stringResource(R.string.answer_next),
                    onClick = actions.onNext,
                    modifier = Modifier.fillMaxWidth(),
                )
                QuietButton(
                    label = stringResource(R.string.new_word_know),
                    onClick = actions.onKnowNewWord,
                )
            }
        },
    ) {
        ArabicWord(frame.info.representative, style = AwnTypography.poster)
        Text(
            text = frame.info.meaning,
            style = AwnTypography.lead,
            color = Awn.field.content,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (frame.sameRootWords.isNotEmpty()) SameRootCard(frame.sameRootWords)
        Text(
            text = stringResource(R.string.new_word_in_quran),
            style = AwnTypography.bodyStrong,
            color = Awn.field.content,
        )
        frame.ayahs.forEach { AyahCard(it, highlights = frame.occurrences.toSet()) }
    }
}

/** The words of the new word's root that the user knows or is learning, drawn by their keys. */
@Composable
private fun SameRootCard(words: List<WordKey>) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .background(Awn.field.softFill, AwnShapes.control)
                .padding(AwnSpacing.medium),
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        Text(
            text = stringResource(R.string.new_word_same_root),
            style = AwnTypography.bodyStrong,
            color = Awn.field.content,
        )
        words.forEach { ArabicWord(it, style = AwnTypography.lead) }
    }
}
