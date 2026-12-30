package app.awn.quran.feature.learn.course

import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.feature.learn.data.StepOutcome
import kotlin.math.max

/** One page of a unit opened from a track: teaching, a check, the practice or the closing page. */
sealed interface UnitPage {
    /**
     * A reading screen with the grids that follow it, or grids alone when no reading screen comes
     * before them. The first screen gives the page its title.
     */
    data class Teaching(val screens: List<LessonScreenData>) : UnitPage

    /** One quiz screen: its questions are asked one at a time on this page. */
    data class Quiz(val screen: LessonScreenData) : UnitPage

    /** [index] counts the checks of the unit from 0. */
    data class Check(val index: Int, val check: CheckWithAnswer) : UnitPage

    /** The practice set: ten items drawn from the unit's pool, one screen each. */
    data object Practice : UnitPage

    data object Done : UnitPage
}

/**
 * The pages of a unit in swipe order: the teaching pages and quizzes in the order of the file,
 * every check, the practice when the unit has any practice item, then the closing page.
 */
fun unitPages(text: LessonText): List<UnitPage> =
    teachingAndQuizPages(text) +
        text.checks.mapIndexed { index, check -> UnitPage.Check(index, check) } +
        listOfNotNull(UnitPage.Practice.takeIf { text.practiceItems.isNotEmpty() }) +
        UnitPage.Done

/** A rough length for the home page: half a minute for each page before the closing one. */
fun minutesOf(text: LessonText): Int = max(1, (unitPages(text).size - 1) / 2)

/** Each quiz is its own page, right after the teaching pages written before it. */
private fun teachingAndQuizPages(text: LessonText): List<UnitPage> {
    val pages = mutableListOf<UnitPage>()
    var run = mutableListOf<LessonScreenData>()
    for (screen in text.screens) {
        when (screen.kind) {
            ScreenKind.Quiz -> {
                pages += teachingPages(run)
                pages += UnitPage.Quiz(screen)
                run = mutableListOf()
            }
            ScreenKind.Reading,
            ScreenKind.Grid -> run += screen
            else -> Unit
        }
    }
    pages += teachingPages(run)
    return pages
}

private fun teachingPages(screens: List<LessonScreenData>): List<UnitPage.Teaching> {
    val pages = mutableListOf<MutableList<LessonScreenData>>()
    for (screen in screens) {
        if (screen.kind == ScreenKind.Grid && pages.isNotEmpty()) {
            pages.last().add(screen)
        } else {
            pages.add(mutableListOf(screen))
        }
    }
    return pages.map { UnitPage.Teaching(it) }
}

/**
 * The answers given in one unit. [chosen] maps a check index to the option picked; the first pick
 * counts, so a user who swipes back cannot change a wrong answer into a right one.
 */
data class UnitAnswers(val chosen: Map<Int, Int> = emptyMap()) {
    fun choose(checkIndex: Int, optionIndex: Int): UnitAnswers =
        if (checkIndex in chosen) this else UnitAnswers(chosen + (checkIndex to optionIndex))

    fun rightCount(checks: List<CheckWithAnswer>): Int =
        checks.indices.count { index -> chosen[index] == checks[index].check.correctIndex }

    /** The indexes of the checks that have no answer yet, in order. */
    fun unanswered(checkCount: Int): List<Int> = (0 until checkCount).filter { it !in chosen }
}

/** What a finished track unit records for its first check: the rating and the step's outcome. */
data class CheckRecord(val rating: FsrsRating, val outcome: String)

/**
 * The record of a unit's first check, rated as the daily plan rates a lesson check: a right answer
 * as Good, a wrong one as Again. Null when the unit has no check.
 */
fun firstCheckRecord(answers: UnitAnswers, checks: List<CheckWithAnswer>): CheckRecord? {
    val first = checks.firstOrNull() ?: return null
    return if (answers.chosen[0] == first.check.correctIndex) {
        CheckRecord(FsrsRating.Good, StepOutcome.CORRECT)
    } else {
        CheckRecord(FsrsRating.Again, StepOutcome.WRONG)
    }
}
