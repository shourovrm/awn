package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.feature.learn.LearnBar
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.course.TrackUnit

/**
 * The numbered units of Reading, Tajweed or Grammar. Any unit can be opened, done or not, so a user
 * can go back over one. A track that is best started later says so in the line under the bar, but
 * its units still open: rows that look like the others and do nothing read as a broken page.
 */
@Composable
internal fun TrackScreen(
    summary: TrackSummary,
    units: List<TrackUnit>,
    onOpen: (TrackUnit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** The saved place of each unit the user left in the middle, by lesson id. */
    progressLines: Map<String, UnitProgressLine> = emptyMap(),
) {
    Column(modifier = modifier.fillMaxSize()) {
        LearnBar(
            title = trackName(summary.track),
            startLinkLabel = stringResource(R.string.back),
            onStartLinkClick = onBack,
        )
        Column(
            modifier =
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = AwnSpacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
        ) {
            MutedLine(trackDetail(summary))
            units.forEachIndexed { index, unit ->
                partHeading(unit, units.getOrNull(index - 1))?.let { GroupHeading(it) }
                val line = progressLines[unit.id]
                StepRow(
                    state = unit.state,
                    title = stringResource(R.string.unit_numbered_title, unit.number, unit.title),
                    detail =
                        line?.let {
                            stringResource(R.string.unit_saved_page, it.pageNumber, it.pageCount)
                        } ?: lettersMarkup(unit),
                    isToday = false,
                    onClick = { onOpen(unit) },
                    progress = line?.reachedFraction,
                )
            }
        }
    }
}

/**
 * The heading above [unit]: the name of a part of several lessons, or one heading for the run of
 * parts that are a single lesson each. Null when [unit] goes on under the heading before it.
 */
@Composable
private fun partHeading(unit: TrackUnit, previous: TrackUnit?): String? {
    val part = unit.part ?: return null
    val previousPart = previous?.part
    return when {
        part.number == previousPart?.number -> null
        part.lessonCount > 1 -> stringResource(R.string.track_part_heading, part.number, part.title)
        previousPart != null && previousPart.lessonCount > 1 ->
            stringResource(R.string.track_other_parts)
        else -> null
    }
}

private fun lettersMarkup(unit: TrackUnit): String? =
    if (unit.letters.isEmpty()) null else unit.letters.joinToString(" ", "[[", "]]")
