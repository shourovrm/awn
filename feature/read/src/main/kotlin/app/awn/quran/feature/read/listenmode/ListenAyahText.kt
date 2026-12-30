package app.awn.quran.feature.read.listenmode

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.core.ui.theme.mutedContent

/** With no translation under it the Arabic has the screen to itself. */
private const val ARABIC_ONLY_FACTOR = 1.3f

/** The part of the ayah being recited, its translation, and a mark for each part. */
@Composable
internal fun ListenAyahText(
    shown: ListenAyah,
    state: ListenModeState,
    modifier: Modifier = Modifier,
) {
    val field = Awn.field
    val translation = shown.translations.getOrNull(state.part)
    val arabicScale =
        state.settings.arabicScale * if (translation == null) ARABIC_ONLY_FACTOR else 1f
    val recitedWord = state.recitedWord.takeIf { state.settings.colourRecitedWord }
    Column(
        modifier =
            modifier
                .widthIn(max = AwnSpacing.listenLineWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AwnSpacing.large, vertical = AwnSpacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text =
                partText(
                    shown,
                    state.part,
                    recitedWord,
                    SpanStyle(color = field.buttonFill, background = field.playingWordFill),
                ),
            style =
                AwnTypography.listenAyah.copy(
                    fontSize = AwnTypography.listenAyah.fontSize * arabicScale,
                    textAlign = TextAlign.Center,
                    textDirection = TextDirection.Rtl,
                ),
            color = field.content,
        )
        if (translation != null) {
            Text(
                text = translation,
                style =
                    AwnTypography.body.copy(
                        fontSize = AwnTypography.body.fontSize * state.settings.translationScale,
                        textAlign = TextAlign.Center,
                    ),
                color = field.mutedContent,
                modifier = Modifier.padding(top = AwnSpacing.small),
            )
        }
        if (shown.parts.size > 1) PartMarks(count = shown.parts.size, current = state.part)
    }
}

/** The words of [part] with [recitedWord], counted from 1 in the whole ayah, in [recitedStyle]. */
private fun partText(
    shown: ListenAyah,
    part: Int,
    recitedWord: Int?,
    recitedStyle: SpanStyle,
): AnnotatedString = buildAnnotatedString {
    val wordIndices = shown.parts[part]
    for (index in wordIndices) {
        if (index > wordIndices.first) append(' ')
        if (index + 1 == recitedWord) {
            withStyle(recitedStyle) { append(shown.words[index]) }
        } else {
            append(shown.words[index])
        }
    }
}

@Composable
private fun PartMarks(count: Int, current: Int) {
    val field = Awn.field
    Row(
        modifier = Modifier.padding(top = AwnSpacing.medium),
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        repeat(count) { part ->
            Box(
                Modifier.width(AwnSpacing.partMarkWidth)
                    .weight(1f, fill = false)
                    .height(AwnSpacing.packProgressHeight)
                    .background(
                        if (part == current) field.buttonFill else field.hairline,
                        AwnShapes.control,
                    ),
            )
        }
    }
}
