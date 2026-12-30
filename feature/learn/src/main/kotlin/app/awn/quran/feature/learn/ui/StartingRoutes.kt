package app.awn.quran.feature.learn.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.awn.quran.feature.learn.course.lessonsBeforePart
import app.awn.quran.feature.learn.course.readingPartTitle
import kotlinx.coroutines.launch

/** The questions that decide where the course starts, and the reading check between them. */
@Composable
internal fun StartingRoutes(route: LearnRoute, context: CourseScreenContext, modifier: Modifier) {
    when (route) {
        LearnRoute.FirstOpen -> FirstQuestionRoute(ReadingLevel.NotYet, context, modifier)
        // The first question again, with today's answer ticked; cards and progress stay.
        LearnRoute.CourseChoices -> {
            val level =
                if (context.choices.includeLetters) ReadingLevel.NotYet else ReadingLevel.Yes
            FirstQuestionRoute(level, context, modifier)
        }
        LearnRoute.ReadingCheck -> ReadingCheckRoute(context, modifier)
        LearnRoute.GoalQuestion -> GoalQuestionRoute(context, modifier)
        else -> error("$route is not a starting question.")
    }
}

@Composable
private fun FirstQuestionRoute(
    initialLevel: ReadingLevel,
    context: CourseScreenContext,
    modifier: Modifier,
) {
    FirstOpenScreen(
        initialLevel = initialLevel,
        onContinue = { level ->
            when (level) {
                ReadingLevel.NotYet ->
                    context.scope.launch {
                        context.services.settings.setIncludeLetters(true)
                        context.services.settings.setCourseStarted()
                        context.goHub()
                    }
                ReadingLevel.Slowly -> context.onRouteChange(LearnRoute.ReadingCheck)
                ReadingLevel.Yes -> context.onRouteChange(LearnRoute.GoalQuestion)
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun ReadingCheckRoute(context: CourseScreenContext, modifier: Modifier) {
    val content = context.runtime.assets.content
    ReadingCheckScreen(
        partTitle = { readingPartTitle(content, it, context.dependencies.languageCode) },
        onStart = { part ->
            context.scope.launch {
                val lessons = lessonsBeforePart(content, part)
                context.services.courseRepository.markLessonsKnown(lessons)
                context.services.settings.setIncludeLetters(true)
                context.services.settings.setCourseStarted()
                context.goHub()
            }
        },
        onAllKnown = { context.onRouteChange(LearnRoute.GoalQuestion) },
        onBack = rememberBackToFirstQuestion(context),
        modifier = modifier,
    )
}

@Composable
private fun GoalQuestionRoute(context: CourseScreenContext, modifier: Modifier) {
    rememberBackToFirstQuestion(context)
    GoalQuestionScreen(
        initialGoal = context.choices.goal,
        onStart = { goal ->
            context.scope.launch {
                context.services.settings.setIncludeLetters(false)
                context.services.settings.setStudyGoal(goal)
                context.services.settings.setCourseStarted()
                context.goHub()
            }
        },
        modifier = modifier,
    )
}

/**
 * Returns to the first question, and takes the system back gesture for it: before the course has
 * started that question is the first-open screen, which leaves the tab on Back.
 */
@Composable
private fun rememberBackToFirstQuestion(context: CourseScreenContext): () -> Unit {
    val courseStarted by context.services.settings.courseStarted.collectAsState(true)
    val back = {
        context.onRouteChange(
            if (courseStarted) LearnRoute.CourseChoices else LearnRoute.FirstOpen,
        )
    }
    BackHandler(onBack = back)
    return back
}
