package app.awn.quran.feature.learn.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.awn.quran.core.data.AyahRef
import app.awn.quran.feature.learn.course.CheckWithAnswer
import app.awn.quran.feature.learn.course.CourseLesson
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.LearnTracks
import app.awn.quran.feature.learn.course.LessonCourse
import app.awn.quran.feature.learn.course.UnitAnswers
import app.awn.quran.feature.learn.course.firstCheckRecord
import app.awn.quran.feature.learn.course.knownLetters
import app.awn.quran.feature.learn.data.StepItemKind
import app.awn.quran.feature.learn.data.StepOutcome
import app.awn.quran.feature.learn.progress.UndoStudyReset
import app.awn.quran.feature.learn.session.StepKind
import app.awn.quran.feature.learn.words.FinishedStep
import app.awn.quran.feature.learn.words.WordCourseRepository
import java.time.Instant
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The track pages and the units opened from them; Quran words reuses the hub's state. */
@Composable
internal fun TrackRoutes(
    route: LearnRoute,
    context: CourseScreenContext,
    hubActions: HubActions,
    dueAyahs: List<AyahRef>,
    modifier: Modifier,
) {
    when (route) {
        is LearnRoute.Track ->
            when (route.track) {
                LearnTrack.Words ->
                    HubRoute(context, dueAyahs) {
                        WordsTrackRoute(it, context, hubActions, modifier)
                    }
                LearnTrack.Grammar -> GrammarRulesRoute(context, modifier)
                else -> TrackRoute(route.track, context, modifier)
            }
        is LearnRoute.GrammarRule -> GrammarRuleRoute(route, context, modifier)
        is LearnRoute.SetPage -> SetPageRoute(route.number, context, modifier)
        is LearnRoute.PageWords -> PageWordsRoute(route.page, context, modifier)
        is LearnRoute.CourseUnit -> CourseUnitRoute(route, context, modifier)
        else -> error("$route is not a track screen.")
    }
}

@Composable
private fun TrackRoute(track: LearnTrack, context: CourseScreenContext, modifier: Modifier) {
    val input = trackInput(context.runtime.lookups, context.snapshot, context.choices)
    val progress by context.services.unitProgress.all().collectAsState(emptyList())
    TrackScreen(
        summary = LearnTracks.summary(track, input),
        units = LearnTracks.units(track, input),
        onOpen = { unit -> context.onRouteChange(LearnRoute.CourseUnit(unit.id, track)) },
        onBack = context::goHub,
        modifier = modifier,
        onStartLessonsAgain = { lessonIds ->
            // Leaving the page must not stop a reset half way.
            val handle =
                withContext(NonCancellable) {
                    context.services.studyReset.clearLessons(lessonIds)
                }
            UndoStudyReset { withContext(NonCancellable) { handle.undo() } }
        },
        progressLines =
            unitProgressLines(
                progress,
                context.runtime.assets.content,
                context.dependencies.languageCode,
            ),
    )
}

@Composable
private fun CourseUnitRoute(
    route: LearnRoute.CourseUnit,
    context: CourseScreenContext,
    modifier: Modifier,
) {
    val lesson = context.runtime.assets.content.lesson(route.id) ?: return
    val savedPageState by
        produceState<Int?>(null, lesson.id) {
            value = context.services.unitProgress.pageOf(lesson.id)
        }
    val savedPage = savedPageState ?: return
    val place = unitPlace(lesson, context)
    val openedAtMillis = remember(lesson.id) { Instant.now().toEpochMilli() }
    val soundsOffer = rememberSoundsOffer(context.dependencies)
    // The unit is drawn again for the next one, so its pages and answers start fresh.
    key(lesson.id) {
        UnitScreen(
            lesson = lesson,
            languageCode = context.dependencies.languageCode,
            place = place,
            actions = unitActions(context, lesson, route, openedAtMillis),
            modifier = modifier,
            soundsOffer = soundsOffer,
            savedPage = savedPage,
        )
    }
}

/** Where [lesson] is in its track, and the letters known once it is finished. */
private fun unitPlace(lesson: CourseLesson, context: CourseScreenContext): UnitPlace? {
    val content = context.runtime.assets.content
    val track = LearnTracks.trackOf(lesson.id, content) ?: return null
    val input = trackInput(context.runtime.lookups, context.snapshot, context.choices)
    val unit = LearnTracks.units(track, input).first { it.id == lesson.id }
    return UnitPlace(
        track = track,
        number = unit.number,
        next = LearnTracks.unitAfter(track, lesson.id, input),
        letters =
            if (lesson.taughtLetters.isEmpty()) null
            else knownLetters(content, input.doneLessonIds + lesson.id),
    )
}

/** What the unit screen does: navigate, record the page on screen, and record a finished unit. */
private fun unitActions(
    context: CourseScreenContext,
    lesson: CourseLesson,
    route: LearnRoute.CourseUnit,
    openedAtMillis: Long,
): UnitActions {
    val progress = context.services.unitProgress
    val backRoute = learnBackFrom(route) ?: LearnRoute.Hub
    return UnitActions(
        onBack = { context.onRouteChange(backRoute) },
        onFinished = { answers ->
            context.scope.launch { finishUnit(context, lesson, answers, openedAtMillis) }
        },
        onNextUnit = { next ->
            context.onRouteChange(
                LearnRoute.CourseUnit(next.id, route.track, route.isOpenedFromWords),
            )
        },
        onPageChange = { page -> context.scope.launch { progress.save(lesson.id, page) } },
        onDonePageShown = { context.scope.launch { progress.finish(lesson.id) } },
        onStartAgain = {
            context.scope.launch { context.services.studyReset.clearLessons(setOf(lesson.id)) }
        },
    )
}

/** Records the unit as done, with whether every check was answered right the first time. */
private suspend fun finishUnit(
    context: CourseScreenContext,
    lesson: CourseLesson,
    answers: UnitAnswers,
    openedAtMillis: Long,
) {
    val checks = lesson.text(context.dependencies.languageCode).checks
    val rightCount = answers.rightCount(checks)
    val outcome =
        when {
            checks.isEmpty() -> StepOutcome.SEEN
            rightCount == checks.size -> StepOutcome.CORRECT
            else -> StepOutcome.WRONG
        }
    val millis = Instant.now().toEpochMilli() - openedAtMillis
    val repository = context.services.courseRepository
    repository.finishLesson(lesson.id, finishedStep(lesson, outcome, millis))
    if (lesson.isGrammar) rateFirstCheck(repository, lesson, answers, checks, millis)
}

/**
 * Rates a grammar unit's first check as the daily plan rates a lesson check. Without it the unit
 * would be done but its grammar point would never come back for review.
 */
private suspend fun rateFirstCheck(
    repository: WordCourseRepository,
    lesson: CourseLesson,
    answers: UnitAnswers,
    checks: List<CheckWithAnswer>,
    millis: Long,
) {
    val record = firstCheckRecord(answers, checks) ?: return
    repository.rateGrammar(lesson.id, record.rating, finishedStep(lesson, record.outcome, millis))
}

private fun finishedStep(lesson: CourseLesson, outcome: String, millis: Long) =
    FinishedStep(StepKind.Lesson, StepItemKind.LESSON, lesson.id, null, outcome, millis)

/** The Grammar lessons: the Grammar track, whose lessons have grammar cards. */
private val CourseLesson.isGrammar: Boolean
    get() = course == LessonCourse.Grammar
