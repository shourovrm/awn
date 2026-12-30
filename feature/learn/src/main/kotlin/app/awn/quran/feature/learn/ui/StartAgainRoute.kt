package app.awn.quran.feature.learn.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.LearnTracks
import app.awn.quran.feature.learn.progress.StoredStudy
import app.awn.quran.feature.learn.progress.StudySection
import app.awn.quran.feature.learn.progress.UndoStudyReset
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

/** Clears one part of the user's study, or all of it. */
@Composable
internal fun StartAgainRoute(context: CourseScreenContext, modifier: Modifier) {
    val studyReset = context.services.studyReset
    val hifz = LocalLearnPageLinks.current.hifzStudy
    val hifzPages by remember(hifz) { hifz?.knownPages() ?: flowOf(0) }.collectAsState(0)
    // Deleting a place in a lesson changes nothing in the snapshot, so changes are counted too.
    var changes by remember { mutableIntStateOf(0) }
    val stored by
        produceState<StoredStudy?>(null, context.snapshot, changes) { value = studyReset.stored() }
    val loaded = stored ?: return
    val input = trackInput(context.runtime.lookups, context.snapshot, context.choices)
    StartAgainScreen(
        figures =
            StartAgainFigures(
                reading = LearnTracks.summary(LearnTrack.Reading, input),
                tajweed = LearnTracks.summary(LearnTrack.Tajweed, input),
                words = context.snapshot.wordsMet,
                rules = LearnTracks.summary(LearnTrack.Grammar, input).doneCount,
                hifzPages = hifzPages,
                stored = loaded,
            ),
        onStartAgain = { section ->
            // Leaving the page must not stop a reset half way.
            val handle = withContext(NonCancellable) { studyReset.clear(section, hifz) }
            if (StudySection.Hifz in section.parts) {
                context.services.progress.forgetAutomaticRatings()
            }
            changes++
            UndoStudyReset {
                withContext(NonCancellable) { handle.undo() }
                changes++
            }
        },
        onBack = context::goMore,
        modifier = modifier,
    )
}
