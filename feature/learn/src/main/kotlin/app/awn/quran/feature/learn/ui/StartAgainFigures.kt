package app.awn.quran.feature.learn.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.progress.StoredStudy
import app.awn.quran.feature.learn.progress.StudySection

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

@Composable
internal fun sectionDetail(section: StudySection, figures: StartAgainFigures): String =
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
internal fun wordCount(count: Int): String =
    pluralStringResource(R.plurals.start_again_word_count, count, count)

@Composable
internal fun ruleCount(count: Int): String =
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
