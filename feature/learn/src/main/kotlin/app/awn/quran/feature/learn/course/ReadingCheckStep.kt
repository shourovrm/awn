package app.awn.quran.feature.learn.course

import app.awn.quran.core.data.WordKey

/**
 * The steps of the reading check, from easy to hard. A step asks one Quran [word], or the first
 * letters when there is none. A user who does not know it starts Reading at part [startPart].
 */
internal enum class ReadingCheckStep(val word: WordKey?, val startPart: Int) {
    Letters(word = null, startPart = 1),
    ShortVowels(word = WordKey(surah = 2, ayah = 29, wordPosition = 3), startPart = 3),
    Tanween(word = WordKey(surah = 112, ayah = 1, wordPosition = 4), startPart = 8),
    Sukun(word = WordKey(surah = 112, ayah = 1, wordPosition = 1), startPart = 9),
    Madd(word = WordKey(surah = 2, ayah = 30, wordPosition = 2), startPart = 10),
    Shaddah(word = WordKey(surah = 1, ayah = 2, wordPosition = 3), startPart = 11);

    /** The step asked when this one was known; null after the last. */
    fun next(): ReadingCheckStep? = entries.getOrNull(ordinal + 1)
}

/** The Reading lessons before [part], which a user who starts there is taken to know. */
internal fun lessonsBeforePart(content: CourseContent, part: Int): List<String> =
    content
        .inCourse(LessonCourse.Letters)
        .filter { it.part != null && it.part < part }
        .map { it.id }

/** The name of Reading part [part] in the lesson language. */
internal fun readingPartTitle(content: CourseContent, part: Int, languageCode: String): String {
    val firstLesson = content.inCourse(LessonCourse.Letters).first { it.part == part }
    val text = firstLesson.text(languageCode)
    return text.partTitle ?: text.title
}
