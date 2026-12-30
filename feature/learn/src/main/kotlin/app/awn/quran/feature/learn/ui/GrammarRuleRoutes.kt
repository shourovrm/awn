package app.awn.quran.feature.learn.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.LearnTracks

/** Every grammar rule in order, to look one up. */
@Composable
internal fun GrammarRulesRoute(context: CourseScreenContext, modifier: Modifier) {
    val content = context.runtime.assets.content
    val input = trackInput(context.runtime.lookups, context.snapshot, context.choices)
    GrammarRulesScreen(
        rules =
            LearnTracks.units(LearnTrack.Grammar, input).map {
                GrammarRuleEntry(it, content.lesson(it.id)?.afterSet)
            },
        onOpen = { id -> context.onRouteChange(LearnRoute.GrammarRule(id)) },
        onBack = context::goHub,
        modifier = modifier,
    )
}

/** One grammar rule on one page. */
@Composable
internal fun GrammarRuleRoute(
    route: LearnRoute.GrammarRule,
    context: CourseScreenContext,
    modifier: Modifier,
) {
    val lesson = context.runtime.assets.content.lesson(route.id) ?: return
    GrammarRuleScreen(
        text = lesson.text(context.dependencies.languageCode),
        onPractise = {
            context.onRouteChange(LearnRoute.CourseUnit(route.id, LearnTrack.Grammar))
        },
        onBack = { context.onRouteChange(learnBackFrom(route) ?: LearnRoute.Hub) },
        modifier = modifier,
    )
}
