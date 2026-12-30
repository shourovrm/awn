package app.awn.quran.feature.learn.ui

import app.awn.quran.feature.learn.course.CourseLesson
import app.awn.quran.feature.learn.course.LessonBlock
import app.awn.quran.feature.learn.words.WordFrequency

/** A rule as the word page links to it. */
internal data class RuleLink(val id: String, val title: String)

/** The rules of [lessons] whose reading screens show the word at [rank], in their order. */
internal fun rulesShowingWord(
    rank: Int,
    lessons: List<CourseLesson>,
    languageCode: String,
    frequency: WordFrequency,
): List<CourseLesson> =
    lessons.filter { lesson ->
        lesson
            .text(languageCode)
            .readingScreens
            .flatMap { it.blocks }
            .filterIsInstance<LessonBlock.Words>()
            .flatMap { it.items }
            .flatMap { it.keys }
            .any { frequency.rankOf(it) == rank }
    }
