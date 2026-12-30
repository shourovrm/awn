package app.awn.quran.feature.learn.course

import app.awn.quran.feature.learn.words.CourseSnapshot
import app.awn.quran.feature.learn.words.WordCard

/**
 * A course with grammar lesson 1 (no word needed), grammar lesson 2 brought by form 25 (set 3) and
 * letters 2, which is part 1 of Reading.
 */
fun fixtureContent(): CourseContent {
    fun lesson(
        id: String,
        course: String,
        order: Int,
        introducedBy: String,
        check: Boolean,
    ): String {
        val reading = """{"kind":"screen","title":"T","blocks":[{"type":"paragraph","text":"x"}]}"""
        val checkScreens =
            """{"kind":"check","title":"C","check":{"question":"q","options":["a","b"],"answer":0}},""" +
                """{"kind":"answer","title":"A","blocks":[{"type":"paragraph","text":"y"}]}"""
        val screens = if (check) "$reading,$checkScreens" else reading
        val part = if (course == "letters") 1 else null
        return """{"id":"$id","course":"$course","part":$part,"order":$order,"introducedBy":[$introducedBy],
            "licence":"x","reviewed":false,"languages":{"en":{"title":"$id","screens":[$screens]}}}"""
    }
    val json =
        """{"formatVersion":1,"references":[],"lessons":[
        ${lesson("grammar-01", "grammar", 1, "", false)},
        ${lesson("grammar-02", "grammar", 2, "\"2:1:25\"", true)},
        ${lesson("letters-02", "letters", 2, "", false)}]}"""
    return CourseContentReader.parse(json)
}

fun wordCard(rank: Int, due: Long = 0, stability: Double? = null, state: Int = 1, lapses: Int = 0) =
    WordCard(
        rank = rank,
        stability = stability,
        difficulty = stability?.let { 5.0 },
        due = due,
        lastReview = null,
        reps = 0,
        lapses = lapses,
        state = state,
        step = 0,
        metAt = 0,
        lastQuestionType = null,
    )

fun snapshotOf(
    cards: List<WordCard> = emptyList(),
    queued: List<Int> = emptyList(),
    doneLessons: Set<String> = emptySet(),
) =
    CourseSnapshot(
        wordCards = cards.associateBy { it.rank },
        queuedRanks = queued,
        grammarCards = emptyMap(),
        doneLessonIds = doneLessons,
        sets = emptyMap(),
    )
