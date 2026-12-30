package app.awn.quran.feature.learn.course

/**
 * The alphabet in the order Reading teaches it, and the letters the user knows: those of the
 * lessons already done.
 */
data class KnownLetters(val all: List<String>, val known: Set<String>)

fun knownLetters(content: CourseContent, doneLessonIds: Set<String>): KnownLetters {
    val lessons = content.inCourse(LessonCourse.Letters)
    val doneLessons = lessons.filter { it.id in doneLessonIds }
    return KnownLetters(
        all = lessons.flatMap { it.taughtLetters },
        known = doneLessons.flatMap { it.taughtLetters }.toSet(),
    )
}
