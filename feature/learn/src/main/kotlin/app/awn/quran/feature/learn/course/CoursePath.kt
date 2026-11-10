package app.awn.quran.feature.learn.course

import app.awn.quran.feature.learn.session.TodayQueue
import app.awn.quran.feature.learn.words.LearnSets
import app.awn.quran.feature.learn.words.WordFrequency
import app.awn.quran.feature.learn.words.WordLevels

/** Where a step of the path stands. */
enum class PathState {
    Done,

    /** The first step not done: what the next session continues with. */
    Next,
    Upcoming,
}

/** One row of the course path on the Learn hub. */
sealed interface PathRow {
    /**
     * The steps done long ago, folded into one row. [lessonIds] are the lessons among them and
     * [sets] the range of sets, null when no set is done.
     */
    data class Folded(val sets: IntRange?, val lessonIds: List<String>, val stepCount: Int) :
        PathRow

    /** A set of ten words; [knownCount] of its [metCount] met words are known. */
    data class SetStep(
        val number: Int,
        val metCount: Int,
        val knownCount: Int,
        val state: PathState,
        val isToday: Boolean,
    ) : PathRow

    /**
     * A lesson. A grammar lesson sits after the set that brought it: [triggerRank] is the most
     * frequent word that brings it and [triggerSet] the set that holds that word.
     */
    data class LessonStep(
        val lessonId: String,
        val triggerRank: Int?,
        val triggerSet: Int?,
        val state: PathState,
        val isToday: Boolean,
    ) : PathRow

    /** Everything after the rows shown, from set [fromSet] on. */
    data class Later(val fromSet: Int) : PathRow
}

/** What the path needs to know about the user. */
data class PathInput(
    val content: CourseContent,
    val frequency: WordFrequency,
    /** Rank of every met word. */
    val metRanks: Set<Int>,
    /** Rank of every known word. */
    val knownRanks: Set<Int>,
    val doneLessonIds: Set<String>,
    /** True when the user chose to start with the letters course. */
    val includeLetters: Boolean,
    val queue: TodayQueue?,
    /** False on the Quran words page, which lists word sets and grammar lessons only. */
    val includeStartLessons: Boolean = true,
)

/**
 * Builds the rows of the path: the start lessons, then the sets in frequency order with each
 * grammar lesson right after the set that brings it. Steps done long ago fold into one row, and the
 * rows after the next sets collapse into "Later", so the path stays short however far the user is.
 */
object CoursePath {

    /** How many done steps stay visible above the next step. */
    const val VISIBLE_DONE_STEPS = 2

    /** How many sets after the current one are listed. */
    const val UPCOMING_SETS = 2

    fun build(input: PathInput): List<PathRow> {
        val steps = PathSteps.orderedSteps(input, lastSet = currentSetNumber(input) + UPCOMING_SETS)
        val nextIndex = nextStepIndex(steps)
        val marked = markNext(steps, nextIndex)
        val foldedCount = (nextIndex - VISIBLE_DONE_STEPS).coerceAtLeast(0)
        val rows = mutableListOf<PathRow>()
        if (foldedCount > 0) rows += folded(marked.take(foldedCount))
        rows += marked.drop(foldedCount)
        rows += PathRow.Later(fromSet = lastSetNumber(marked) + 1)
        return rows
    }

    /**
     * Every set of the word levels in order, each grammar lesson after the set that brings it, with
     * the next step marked. Nothing is folded and there is no "Later" row: the Quran words page
     * groups the rows by level itself. The list ends at the last set of the last level, or at the
     * last set that has a word when the word list is shorter.
     */
    fun buildAllSets(input: PathInput): List<PathRow> {
        val steps = PathSteps.orderedSteps(input, lastSet = lastSetOfCourse(input))
        return markNext(steps, nextStepIndex(steps))
    }

    private fun lastSetOfCourse(input: PathInput): Int {
        val setsWithWords = LearnSets.numberOf(input.frequency.formCount)
        return minOf(setsWithWords, WordLevels.all.last().sets.last)
    }

    private fun nextStepIndex(steps: List<PathRow>): Int {
        val firstNotDone = steps.indexOfFirst { it.stateOrNull() != PathState.Done }
        return if (firstNotDone == -1) steps.size else firstNotDone
    }

    private fun markNext(steps: List<PathRow>, nextIndex: Int): List<PathRow> =
        steps.mapIndexed { index, step ->
            if (index == nextIndex) step.asNext() else step
        }

    private fun currentSetNumber(input: PathInput): Int {
        var number = 1
        while (
            LearnSets.ranksOf(number).all { it in input.metRanks || it > input.frequency.formCount }
        ) number++
        return number
    }

    private fun PathRow.stateOrNull(): PathState? =
        when (this) {
            is PathRow.SetStep -> state
            is PathRow.LessonStep -> state
            else -> null
        }

    private fun PathRow.asNext(): PathRow =
        when (this) {
            is PathRow.SetStep -> copy(state = PathState.Next)
            is PathRow.LessonStep -> copy(state = PathState.Next)
            else -> this
        }

    private fun folded(done: List<PathRow>): PathRow.Folded {
        val setNumbers = done.filterIsInstance<PathRow.SetStep>().map { it.number }
        return PathRow.Folded(
            sets = if (setNumbers.isEmpty()) null else setNumbers.min()..setNumbers.max(),
            lessonIds = done.filterIsInstance<PathRow.LessonStep>().map { it.lessonId },
            stepCount = done.size,
        )
    }

    private fun lastSetNumber(rows: List<PathRow>): Int =
        rows.filterIsInstance<PathRow.SetStep>().maxOf { it.number }
}
