package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.quranfont.QuranWordText
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.feature.learn.LearnBar
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.ReadingCheckStep
import app.awn.quran.feature.learn.sound.LocalUnitSounds
import app.awn.quran.feature.learn.sound.WordSoundStatus
import kotlinx.coroutines.launch

private const val CHECK_LETTERS = "ج ع ق ه"

/**
 * The reading check: one step at a time until one is not known, then where Reading starts.
 * [onStart] gets the part to start on, and [onAllKnown] is called when every step was known.
 */
@Composable
internal fun ReadingCheckScreen(
    partTitle: (Int) -> String,
    onStart: (part: Int) -> Unit,
    onAllKnown: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var step by rememberSaveable { mutableStateOf(ReadingCheckStep.Letters) }
    var startPart by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(modifier = modifier.fillMaxSize()) {
        LearnBar(
            title = stringResource(R.string.check_title),
            startLinkLabel = stringResource(R.string.back),
            onStartLinkClick = onBack,
        )
        val part = startPart
        if (part == null) {
            CheckStep(
                step = step,
                onKnown = {
                    val next = step.next()
                    if (next == null) onAllKnown() else step = next
                },
                onNotKnown = { startPart = step.startPart },
            )
        } else {
            CheckResult(part, partTitle(part), onStart)
        }
    }
}

@Composable
private fun ColumnScope.CheckStep(
    step: ReadingCheckStep,
    onKnown: () -> Unit,
    onNotKnown: () -> Unit,
) {
    val number = step.ordinal + 1
    val count = ReadingCheckStep.entries.size
    Column(
        modifier =
            Modifier.weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AwnSpacing.screenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        MutedLine(stringResource(R.string.practice_progress, number, count))
        ThinProgressBar(number.toFloat() / count)
        val word = step.word
        if (word == null) {
            CheckQuestion(stringResource(R.string.check_letters_question))
            ArabicText(CHECK_LETTERS, AwnTypography.lessonLetterSize, Awn.field.content)
        } else {
            CheckQuestion(stringResource(R.string.check_word_question))
            QuranWordText(
                key = word,
                style = AwnTypography.quran.copy(fontSize = AwnTypography.lessonLetterSize),
            )
            HearWord(word)
        }
    }
    Column(modifier = Modifier.padding(AwnSpacing.screenMargin)) {
        AwnButton(
            label =
                stringResource(
                    if (step.word == null) R.string.check_yes else R.string.check_same,
                ),
            onClick = onKnown,
            modifier = Modifier.fillMaxWidth(),
        )
        QuietButton(stringResource(R.string.check_not_yet), onClick = onNotKnown)
    }
}

@Composable
private fun CheckQuestion(text: String) {
    Text(
        text = text,
        style = AwnTypography.lead,
        color = Awn.field.content,
        textAlign = TextAlign.Center,
    )
}

/** The play button for [word], or the download while its sound is not on the phone. */
@Composable
private fun HearWord(word: WordKey) {
    val sounds = LocalUnitSounds.current
    val scope = rememberCoroutineScope()
    var downloadRequests by remember { mutableIntStateOf(0) }
    var cannotPlay by remember(word) { mutableStateOf(false) }
    val status by rememberWordSoundStatus(word, sounds, downloadRequests)
    MutedLine(stringResource(R.string.check_listen))
    val missing = status as? WordSoundStatus.Missing
    if (missing == null) {
        PlaySoundButton { scope.launch { cannotPlay = !sounds.playWord(word) } }
        if (cannotPlay) CannotPlayLine()
    } else {
        WordSoundOffer(
            status = missing,
            onDownload = {
                sounds.downloadWordSound(missing.packId)
                downloadRequests++
            },
        )
    }
}

@Composable
private fun ColumnScope.CheckResult(part: Int, title: String, onStart: (part: Int) -> Unit) {
    Column(
        modifier =
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AwnSpacing.screenMargin, vertical = AwnSpacing.large),
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        Text(
            text = stringResource(R.string.check_result_title, title),
            style = AwnTypography.title,
            color = Awn.field.content,
        )
        MutedLine(
            if (part == 1) stringResource(R.string.check_result_first)
            else stringResource(R.string.check_result_known, part - 1),
        )
    }
    Column(modifier = Modifier.padding(AwnSpacing.screenMargin)) {
        AwnButton(
            label = stringResource(R.string.course_start),
            onClick = { onStart(part) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (part > 1) {
            QuietButton(
                stringResource(R.string.check_from_first_letter),
                onClick = { onStart(1) },
            )
        }
    }
}
