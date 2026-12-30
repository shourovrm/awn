package app.awn.quran.feature.learn.course

import app.awn.quran.feature.learn.words.LearnSets

/**
 * The steps of the course path in order: the start lessons, then each set of words with the grammar
 * lessons that its words bring up placed after it. Nothing is folded here; [CoursePath] folds the
 * done steps and marks the next one.
 */
internal object PathSteps {

    fun orderedSteps(input: PathInput, lastSet: Int): List<PathRow> {
        val todaySets = input.queue?.newWords.orEmpty().map(LearnSets::numberOf).toSet()
        val todayLessons = input.queue?.lessonIds.orEmpty().toSet()
        val grammar = placedGrammar(input)
        val steps = mutableListOf<PathRow>()
        startLessons(input, grammar).forEach {
            steps += lessonStep(it, input, todayLessons, afterSet = null)
        }
        for (number in 1..lastSet) {
            steps += setStep(number, input, number in todaySets)
            for ((lesson, placedSet) in grammar) {
                if (placedSet == number) {
                    steps += lessonStep(lesson, input, todayLessons, number)
                }
            }
        }
        return steps
    }

    /** Each grammar rule with the set it sits after: 0 for one that needs no word. */
    private fun placedGrammar(input: PathInput): List<Pair<CourseLesson, Int>> =
        input.content.inCourse(LessonCourse.Grammar).map { it to (it.afterSet ?: 0) }

    /** The Reading units when the user chose the letters, then the grammar lessons with no word. */
    private fun startLessons(
        input: PathInput,
        grammar: List<Pair<CourseLesson, Int>>,
    ): List<CourseLesson> {
        if (!input.includeStartLessons) return emptyList()
        val letters =
            if (input.includeLetters) input.content.inCourse(LessonCourse.Letters) else emptyList()
        return letters + grammar.filter { it.second == 0 }.map { it.first }
    }

    private fun setStep(number: Int, input: PathInput, isToday: Boolean): PathRow.SetStep {
        val ranks = LearnSets.ranksOf(number).filter { it <= input.frequency.formCount }
        val met = ranks.count { it in input.metRanks }
        val known = ranks.count { it in input.knownRanks }
        val state = if (met == ranks.size) PathState.Done else PathState.Upcoming
        return PathRow.SetStep(number, met, known, state, isToday)
    }

    private fun lessonStep(
        lesson: CourseLesson,
        input: PathInput,
        todayLessons: Set<String>,
        afterSet: Int?,
    ): PathRow.LessonStep =
        PathRow.LessonStep(
            lessonId = lesson.id,
            afterSet = afterSet,
            state = if (lesson.id in input.doneLessonIds) PathState.Done else PathState.Upcoming,
            isToday = lesson.id in todayLessons,
        )
}
