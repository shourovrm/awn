package app.awn.quran.feature.learn.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch

/** The questions that decide where the course starts, and the reading check between them. */
@Composable
internal fun StartingRoutes(route: LearnRoute, context: CourseScreenContext, modifier: Modifier) {
    when (route) {
        LearnRoute.FirstOpen -> FirstOpenRoute(context, modifier)
        LearnRoute.CourseChoices -> CourseChoicesRoute(context, modifier)
        else -> error("$route is not built yet.")
    }
}

@Composable
private fun FirstOpenRoute(context: CourseScreenContext, modifier: Modifier) {
    FirstOpenScreen(
        onContinue = { includeLetters ->
            context.scope.launch {
                val settings = context.services.settings
                settings.setIncludeLetters(includeLetters)
                settings.setCourseStarted()
                context.goHub()
            }
        },
        modifier = modifier,
    )
}

/** The first question again, with today's answer ticked; saving keeps the cards and progress. */
@Composable
private fun CourseChoicesRoute(context: CourseScreenContext, modifier: Modifier) {
    FirstOpenScreen(
        includeLetters = context.choices.includeLetters,
        onContinue = { includeLetters ->
            context.scope.launch {
                context.services.settings.setIncludeLetters(includeLetters)
                context.goHub()
            }
        },
        modifier = modifier,
    )
}
