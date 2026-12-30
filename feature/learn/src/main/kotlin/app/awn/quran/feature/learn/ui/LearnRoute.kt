package app.awn.quran.feature.learn.ui

import androidx.compose.runtime.saveable.Saver
import app.awn.quran.core.data.WordRoot
import app.awn.quran.feature.learn.course.LearnTrack

/** Where the user is inside the Learn tab. */
internal sealed interface LearnRoute {
    data object FirstOpen : LearnRoute

    data object Hub : LearnRoute

    /** The figures, the quiz and the course settings, opened from the hub. */
    data object More : LearnRoute

    /** The question of the first screen, opened again from [More]. */
    data object CourseChoices : LearnRoute

    /** The short reading check of a user who reads slowly: it finds the part to start on. */
    data object ReadingCheck : LearnRoute

    /** What a user who reads already wants first: the meaning or the recitation. */
    data object GoalQuestion : LearnRoute

    /** Clears one part of the user's study, or all of it, opened from [More]. */
    data object StartAgain : LearnRoute

    /** A grammar rule to look up; [from] is the screen Back returns to, the rules when null. */
    data class GrammarRule(val id: String, val from: LearnRoute? = null) : LearnRoute

    /** [isOwnQuiz] is true for a quiz the user started, which never changes the schedule. */
    data class Session(val isOwnQuiz: Boolean) : LearnRoute

    data object QuizStart : LearnRoute

    data object WordList : LearnRoute

    /** A word's page; [from] is the screen Back returns to, the word list when null. */
    data class WordPage(val rank: Int, val from: LearnRoute? = null) : LearnRoute

    /** The ten words of one set of the Quran words track. */
    data class SetPage(val number: Int) : LearnRoute

    /** Every ayah the word at [rank] appears in; Back returns to [from]. */
    data class WordAyahs(val rank: Int, val from: WordPage) : LearnRoute

    /**
     * The words of [root]; [from] is the screen Back returns to. A root opened from the Quran
     * screen has no [from]: Back goes to the Quran page it came from.
     */
    data class RootPage(val root: WordRoot, val from: LearnRoute? = null) : LearnRoute

    /** Every distinct word on one Quran page, with the user's progress on each. */
    data class PageWords(val page: Int) : LearnRoute

    data object Sources : LearnRoute

    /** The word course's progress: words known and the share of the Quran they cover. */
    data object Progress : LearnRoute

    /** The existing reading progress page: streak, pages and memorised ayahs. */
    data object ReadingProgress : LearnRoute

    /**
     * The ayah-by-ayah revision session, started from [ReviseAyahs] when the Quran screen cannot.
     */
    data object Revision : LearnRoute

    /** What is due today and in the next week; its Start button leads to [Revision]. */
    data object ReviseAyahs : LearnRoute

    /** The numbered units of one track. */
    data class Track(val track: LearnTrack) : LearnRoute

    /**
     * A course unit, page by page; [track] is the track it was opened from, if any. A grammar
     * lesson linked from the Quran words track has [isOpenedFromWords] set, so Back returns there
     * and not to the grammar list.
     */
    data class CourseUnit(
        val id: String,
        val track: LearnTrack?,
        val isOpenedFromWords: Boolean = false,
    ) : LearnRoute
}

/**
 * Keeps the route across a turned screen or a recreated activity. A route is saved as one text: its
 * name, then the track and the unit id where it has them. A running session cannot be saved (its
 * questions and answers live in a controller), so it comes back as the hub.
 */
internal val LearnRouteSaver: Saver<LearnRoute?, String> =
    Saver(
        save = { route -> route?.let(::encodeLearnRoute) },
        restore = { saved -> decodeLearnRoute(saved) },
    )

private const val ROUTE_SEPARATOR = "|"
private const val NO_TRACK = "-"

/** The routes that carry no values, by the name they are saved under. */
private val SIMPLE_ROUTES: Map<String, LearnRoute> =
    mapOf(
        "first_open" to LearnRoute.FirstOpen,
        "hub" to LearnRoute.Hub,
        "more" to LearnRoute.More,
        "course_choices" to LearnRoute.CourseChoices,
        "reading_check" to LearnRoute.ReadingCheck,
        "goal_question" to LearnRoute.GoalQuestion,
        "start_again" to LearnRoute.StartAgain,
        "quiz_start" to LearnRoute.QuizStart,
        "word_list" to LearnRoute.WordList,
        "sources" to LearnRoute.Sources,
        "progress" to LearnRoute.Progress,
        "reading_progress" to LearnRoute.ReadingProgress,
        "revision" to LearnRoute.Revision,
        "revise_ayahs" to LearnRoute.ReviseAyahs,
    )

internal fun encodeLearnRoute(route: LearnRoute): String =
    when (route) {
        is LearnRoute.Session -> "hub"
        is LearnRoute.WordPage -> encodeWordPage(route)
        is LearnRoute.WordAyahs ->
            listOf("word_ayahs", route.rank, encodeLearnRoute(route.from))
                .joinToString(ROUTE_SEPARATOR)
        is LearnRoute.RootPage -> encodeRootPage(route)
        is LearnRoute.SetPage -> listOf("set_page", route.number).joinToString(ROUTE_SEPARATOR)
        is LearnRoute.PageWords -> listOf("page_words", route.page).joinToString(ROUTE_SEPARATOR)
        is LearnRoute.Track -> listOf("track", route.track.name).joinToString(ROUTE_SEPARATOR)
        is LearnRoute.CourseUnit -> encodeUnit(route)
        is LearnRoute.GrammarRule -> encodeGrammarRule(route)
        else -> SIMPLE_ROUTES.entries.first { it.value == route }.key
    }

internal fun decodeLearnRoute(saved: String): LearnRoute? {
    val parts = saved.split(ROUTE_SEPARATOR, limit = 3)
    return SIMPLE_ROUTES[parts[0]] ?: decodeRouteWithValues(parts)
}

private fun decodeRouteWithValues(parts: List<String>): LearnRoute? =
    when (parts[0]) {
        "word_page" -> decodeWordPage(parts)
        "word_ayahs" -> decodeWordAyahs(parts)
        "root_page" -> decodeRootPage(parts)
        "set_page" -> parts.getOrNull(1)?.toIntOrNull()?.let { LearnRoute.SetPage(it) }
        "page_words" -> parts.getOrNull(1)?.toIntOrNull()?.let { LearnRoute.PageWords(it) }
        "track" -> parts.getOrNull(1)?.let { LearnRoute.Track(LearnTrack.valueOf(it)) }
        "grammar_rule" -> decodeGrammarRule(parts)
        "unit" -> decodeUnit(parts, isOpenedFromWords = false)
        "unit_from_words" -> decodeUnit(parts, isOpenedFromWords = true)
        else -> null
    }

private fun encodeUnit(route: LearnRoute.CourseUnit): String {
    val name = if (route.isOpenedFromWords) "unit_from_words" else "unit"
    return listOf(name, route.track?.name ?: NO_TRACK, route.id).joinToString(ROUTE_SEPARATOR)
}

private fun decodeUnit(parts: List<String>, isOpenedFromWords: Boolean): LearnRoute? {
    val trackName = parts.getOrNull(1)
    val unitId = parts.getOrNull(2)
    val track = trackName?.takeUnless { it == NO_TRACK }?.let { LearnTrack.valueOf(it) }
    return if (trackName == null || unitId == null) null
    else LearnRoute.CourseUnit(unitId, track, isOpenedFromWords)
}

private fun encodeGrammarRule(route: LearnRoute.GrammarRule): String {
    val parts = mutableListOf("grammar_rule", route.id)
    route.from?.let { parts += encodeLearnRoute(it) }
    return parts.joinToString(ROUTE_SEPARATOR)
}

private fun decodeGrammarRule(parts: List<String>): LearnRoute? =
    parts.getOrNull(1)?.let { id ->
        LearnRoute.GrammarRule(id, parts.getOrNull(2)?.let(::decodeLearnRoute))
    }

// The screen Back returns to is saved as the rest of the text after the rank, which the split with
// a limit of three keeps whole.
private fun encodeWordPage(route: LearnRoute.WordPage): String {
    val parts = mutableListOf("word_page", route.rank.toString())
    route.from?.let { parts += encodeLearnRoute(it) }
    return parts.joinToString(ROUTE_SEPARATOR)
}

private fun decodeWordPage(parts: List<String>): LearnRoute? {
    val rank = parts.getOrNull(1)?.toIntOrNull() ?: return null
    return LearnRoute.WordPage(rank, parts.getOrNull(2)?.let(::decodeLearnRoute))
}

// The root's id, count and letters come first; the screen Back returns to is the rest of the text,
// which the second split keeps whole. The letters hold no separator.
private fun encodeRootPage(route: LearnRoute.RootPage): String {
    val root = route.root
    val parts =
        mutableListOf("root_page", root.id.toString(), root.quranWordCount.toString(), root.letters)
    route.from?.let { parts += encodeLearnRoute(it) }
    return parts.joinToString(ROUTE_SEPARATOR)
}

private fun decodeRootPage(parts: List<String>): LearnRoute? {
    val id = parts.getOrNull(1)?.toIntOrNull()
    val fields = parts.getOrNull(2)?.split(ROUTE_SEPARATOR, limit = 3).orEmpty()
    val count = fields.getOrNull(0)?.toIntOrNull()
    val letters = fields.getOrNull(1)
    if (id == null || count == null || letters == null) return null
    val root = WordRoot(id, letters, count)
    return LearnRoute.RootPage(root, fields.getOrNull(2)?.let(::decodeLearnRoute))
}

private fun decodeWordAyahs(parts: List<String>): LearnRoute? {
    val rank = parts.getOrNull(1)?.toIntOrNull() ?: return null
    val from = parts.getOrNull(2)?.let(::decodeLearnRoute) as? LearnRoute.WordPage
    return LearnRoute.WordAyahs(rank, from ?: LearnRoute.WordPage(rank))
}
