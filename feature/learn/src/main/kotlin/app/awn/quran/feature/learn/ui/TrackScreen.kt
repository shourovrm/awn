package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.components.AwnConfirmDialog
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.feature.learn.LearnBar
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.PathState
import app.awn.quran.feature.learn.course.ReadingPart
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.course.TrackUnit
import app.awn.quran.feature.learn.progress.UndoStudyReset
import kotlinx.coroutines.launch

/**
 * The numbered units of Reading or Tajweed. Any unit can be opened, done or not, so a user can go
 * back over one. A track that is best started later says so in the line under the bar, but its
 * units still open: rows that look like the others and do nothing read as a broken page.
 */
@Composable
internal fun TrackScreen(
    summary: TrackSummary,
    units: List<TrackUnit>,
    onOpen: (TrackUnit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Forgets the lessons with these ids, for starting a part again. */
    onStartLessonsAgain: suspend (Set<String>) -> UndoStudyReset = { UndoStudyReset {} },
    /** The saved place of each unit the user left in the middle, by lesson id. */
    progressLines: Map<String, UnitProgressLine> = emptyMap(),
) {
    var asked by remember { mutableStateOf<ReadingPart?>(null) }
    var undo by remember { mutableStateOf<UndoStudyReset?>(null) }
    val scope = rememberCoroutineScope()
    Box(modifier = modifier.fillMaxSize()) {
        TrackUnits(summary, units, onOpen, onBack, onAskStartAgain = { asked = it }, progressLines)
        StartedAgainMessage(undo, onGone = { undo = null })
    }
    asked?.let { part ->
        AwnConfirmDialog(
            title = stringResource(R.string.start_again_question, part.title),
            message = stringResource(R.string.part_start_again_message),
            confirmLabel = stringResource(R.string.start_again_title),
            dismissLabel = stringResource(R.string.start_again_keep),
            onConfirm = {
                asked = null
                val lessonIds = units.filter { it.part == part }.map { it.id }.toSet()
                scope.launch { undo = onStartLessonsAgain(lessonIds) }
            },
            onDismiss = { asked = null },
        )
    }
}

@Composable
private fun TrackUnits(
    summary: TrackSummary,
    units: List<TrackUnit>,
    onOpen: (TrackUnit) -> Unit,
    onBack: () -> Unit,
    onAskStartAgain: (ReadingPart) -> Unit,
    progressLines: Map<String, UnitProgressLine>,
) {
    Column(modifier = Modifier.fillMaxSize()) {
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
                PartHeading(unit, units.getOrNull(index - 1), units, progressLines, onAskStartAgain)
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
 * parts that are a single lesson each. Nothing when [unit] goes on under the heading before it.
 */
@Composable
private fun PartHeading(
    unit: TrackUnit,
    previous: TrackUnit?,
    units: List<TrackUnit>,
    progressLines: Map<String, UnitProgressLine>,
    onAskStartAgain: (ReadingPart) -> Unit,
) {
    val part = unit.part ?: return
    val previousPart = previous?.part
    if (part.number == previousPart?.number) return
    if (part.lessonCount > 1) {
        val isStarted = units.any {
            it.part == part && (it.state == PathState.Done || it.id in progressLines)
        }
        NamedPartHeading(part, onStartAgain = { onAskStartAgain(part) }.takeIf { isStarted })
    } else if (previousPart != null && previousPart.lessonCount > 1) {
        GroupHeading(stringResource(R.string.track_other_parts))
    }
}

/** The name of [part], with a menu to start it again once some of it is done. */
@Composable
private fun NamedPartHeading(part: ReadingPart, onStartAgain: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.weight(1f)) {
            GroupHeading(stringResource(R.string.track_part_heading, part.number, part.title))
        }
        if (onStartAgain != null) {
            StartAgainMenu(
                description = stringResource(R.string.part_options),
                label = stringResource(R.string.part_start_again),
                onStartAgain = onStartAgain,
            )
        }
    }
}

private fun lettersMarkup(unit: TrackUnit): String? =
    if (unit.letters.isEmpty()) null else unit.letters.joinToString(" ", "[[", "]]")
