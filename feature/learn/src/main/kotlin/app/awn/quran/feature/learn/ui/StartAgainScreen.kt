package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.components.AwnConfirmDialog
import app.awn.quran.core.ui.components.SettingsInfoRow
import app.awn.quran.core.ui.components.SettingsLinkRow
import app.awn.quran.core.ui.components.UndoMessage
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.feature.learn.LearnBar
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.progress.StoredStudy
import app.awn.quran.feature.learn.progress.StudySection
import app.awn.quran.feature.learn.progress.UndoStudyReset
import kotlinx.coroutines.launch

/** What each section would lose. */
internal data class StartAgainFigures(
    val reading: TrackSummary,
    val tajweed: TrackSummary,
    val words: Int,
    val rules: Int,
    val hifzPages: Int,
    val stored: StoredStudy,
) {
    fun isStarted(section: StudySection): Boolean =
        section.parts.any {
            it in stored.sections || (it == StudySection.Hifz && hifzPages > 0)
        }
}

/**
 * One row for each section. A tap asks first, and the message at the bottom undoes it while it
 * stays; the deleted study is held in memory only, so leaving the page keeps the reset.
 */
@Composable
internal fun StartAgainScreen(
    figures: StartAgainFigures,
    onStartAgain: suspend (StudySection) -> UndoStudyReset,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var asked by remember { mutableStateOf<StudySection?>(null) }
    var undo by remember { mutableStateOf<UndoStudyReset?>(null) }
    val scope = rememberCoroutineScope()
    Box(modifier = modifier.fillMaxSize()) {
        StartAgainRows(figures, onAsk = { asked = it }, onBack = onBack)
        undo?.let { handle ->
            key(handle) {
                UndoMessage(
                    message = stringResource(R.string.start_again_done),
                    actionLabel = stringResource(R.string.start_again_undo),
                    onAction = {
                        undo = null
                        scope.launch { handle.undo() }
                    },
                    onTimeout = { undo = null },
                    modifier =
                        Modifier.align(Alignment.BottomCenter)
                            .padding(
                                horizontal = AwnSpacing.screenMargin,
                                vertical = AwnSpacing.medium,
                            ),
                )
            }
        }
    }
    asked?.let { section ->
        StartAgainDialog(
            section = section,
            figures = figures,
            onConfirm = {
                asked = null
                scope.launch { undo = onStartAgain(section) }
            },
            onDismiss = { asked = null },
        )
    }
}

@Composable
private fun StartAgainRows(
    figures: StartAgainFigures,
    onAsk: (StudySection) -> Unit,
    onBack: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LearnBar(
            title = stringResource(R.string.start_again_title),
            startLinkLabel = stringResource(R.string.back),
            onStartLinkClick = onBack,
        )
        Column(
            modifier =
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = AwnSpacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
        ) {
            MutedLine(stringResource(R.string.start_again_intro))
            StudySection.entries.forEach { section ->
                if (section == StudySection.Everything) {
                    GroupHeading(stringResource(R.string.start_again_everything))
                }
                SectionRow(section, figures, onClick = { onAsk(section) })
            }
        }
    }
}

@Composable
private fun SectionRow(section: StudySection, figures: StartAgainFigures, onClick: () -> Unit) {
    val name = sectionName(section)
    if (figures.isStarted(section)) {
        SettingsLinkRow(label = name, value = sectionDetail(section, figures), onClick = onClick)
    } else {
        SettingsInfoRow(label = name, value = stringResource(R.string.start_again_not_started))
    }
}

@Composable
private fun sectionName(section: StudySection): String =
    when (section) {
        StudySection.ReadArabic -> trackName(LearnTrack.Reading)
        StudySection.WordsAndGrammar -> stringResource(R.string.start_again_words_and_grammar)
        StudySection.Tajweed -> trackName(LearnTrack.Tajweed)
        StudySection.Hifz -> stringResource(R.string.start_again_hifz)
        StudySection.Everything -> stringResource(R.string.start_again_all)
    }

@Composable
private fun sectionDetail(section: StudySection, figures: StartAgainFigures): String =
    when (section) {
        StudySection.ReadArabic -> lessonsDone(figures.reading)
        StudySection.WordsAndGrammar ->
            stringResource(
                R.string.start_again_two_figures,
                wordCount(figures.words),
                ruleCount(figures.rules),
            )
        StudySection.Tajweed -> lessonsDone(figures.tajweed)
        StudySection.Hifz -> hifzDetail(figures)
        StudySection.Everything -> stringResource(R.string.start_again_all_detail)
    }

@Composable
private fun lessonsDone(summary: TrackSummary): String =
    pluralStringResource(
        R.plurals.start_again_lessons_done,
        summary.unitCount,
        summary.doneCount,
        summary.unitCount,
    )

@Composable
private fun wordCount(count: Int): String =
    pluralStringResource(R.plurals.start_again_word_count, count, count)

@Composable
private fun ruleCount(count: Int): String =
    pluralStringResource(R.plurals.start_again_rule_count, count, count)

/** The pages memorised, and the ayahs in revision when there are any. */
@Composable
private fun hifzDetail(figures: StartAgainFigures): String {
    val pages =
        pluralStringResource(
            R.plurals.start_again_pages_memorised,
            figures.hifzPages,
            figures.hifzPages,
        )
    val ayahCount = figures.stored.revisionAyahs
    if (ayahCount == 0) return pages
    val ayahs = pluralStringResource(R.plurals.start_again_ayahs_in_revision, ayahCount, ayahCount)
    return stringResource(R.string.start_again_two_figures, pages, ayahs)
}

@Composable
private fun StartAgainDialog(
    section: StudySection,
    figures: StartAgainFigures,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title =
        if (section == StudySection.Everything) {
            stringResource(R.string.start_again_all_question)
        } else {
            stringResource(R.string.start_again_question, sectionName(section))
        }
    AwnConfirmDialog(
        title = title,
        message = forgottenMessage(section, figures),
        confirmLabel = stringResource(R.string.start_again_title),
        dismissLabel = stringResource(R.string.start_again_keep),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
private fun forgottenMessage(section: StudySection, figures: StartAgainFigures): String =
    when (section) {
        StudySection.ReadArabic -> stringResource(R.string.start_again_reading_message)
        StudySection.WordsAndGrammar ->
            stringResource(
                R.string.start_again_words_message,
                wordCount(figures.words),
                ruleCount(figures.rules),
            )
        StudySection.Tajweed -> stringResource(R.string.start_again_tajweed_message)
        StudySection.Hifz -> stringResource(R.string.start_again_hifz_message)
        StudySection.Everything -> stringResource(R.string.start_again_all_message)
    }
