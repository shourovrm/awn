package app.awn.quran.feature.learn.course

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The lesson reader parses with org.json, which only Robolectric provides on the JVM.
@RunWith(RobolectricTestRunner::class)
class LearnTracksTest {

    private fun input(done: Set<String> = emptySet(), includeLetters: Boolean = true) =
        TrackInput(
            content = readingContent(),
            languageCode = "en",
            doneLessonIds = done,
            includeLetters = includeLetters,
        )

    @Test
    fun `reading units are numbered in course order and the first not done is next`() {
        val units = LearnTracks.units(LearnTrack.Reading, input(done = setOf("letters-01")))

        assertEquals(listOf("letters-01", "letters-02", "letters-03"), units.map { it.id })
        assertEquals(listOf(1, 2, 2), units.map { it.number })
        assertEquals(
            listOf(PathState.Done, PathState.Next, PathState.Upcoming),
            units.map { it.state },
        )
    }

    @Test
    fun `grammar lists its lessons in course order`() {
        val units = LearnTracks.units(LearnTrack.Grammar, input())

        assertEquals(listOf("grammar-01", "grammar-02"), units.map { it.id })
    }

    @Test
    fun `tajweed lists its units by order`() {
        val units = LearnTracks.units(LearnTrack.Tajweed, input())

        assertEquals(listOf("tajweed-11-first", "tajweed-12-second"), units.map { it.id })
        assertEquals(listOf(1, 2), units.map { it.number })
    }

    @Test
    fun `tajweed waits for the reading units when the user starts with the letters`() {
        val closed = LearnTracks.summary(LearnTrack.Tajweed, input())
        val allReadingDone = setOf("letters-01", "letters-02", "letters-03")
        val open = LearnTracks.summary(LearnTrack.Tajweed, input(done = allReadingDone))

        assertEquals(11, closed.opensAfterReadingPart)
        assertNull(open.opensAfterReadingPart)
    }

    @Test
    fun `tajweed is open at once for a user who already reads`() {
        val summary = LearnTracks.summary(LearnTrack.Tajweed, input(includeLetters = false))

        assertNull(summary.opensAfterReadingPart)
    }

    @Test
    fun `a lesson of a split part is numbered inside the part`() {
        val units = LearnTracks.units(LearnTrack.Reading, input())

        assertEquals(ReadingPart(1, "The letters", lessonCount = 2), units[1].part)
        assertEquals(2, units[1].number)
        assertEquals(ReadingPart(2, "letters-03", lessonCount = 1), units[2].part)
        assertEquals(2, units[2].number)
    }

    @Test
    fun `the letters of the finished lessons are known`() {
        val letters = knownLetters(readingContent(), doneLessonIds = setOf("letters-01"))

        assertEquals(KnownLetters(all = listOf("ا", "ب"), known = setOf("ا")), letters)
    }

    @Test
    fun `the unit after the last one is null`() {
        assertEquals(
            "letters-02",
            LearnTracks.unitAfter(LearnTrack.Reading, "letters-01", input())?.id,
        )
        assertNull(LearnTracks.unitAfter(LearnTrack.Reading, "letters-03", input()))
    }

    @Test
    fun `a lesson id maps to its track`() {
        val content = readingContent()

        assertEquals(LearnTrack.Reading, LearnTracks.trackOf("letters-02", content))
        assertEquals(LearnTrack.Grammar, LearnTracks.trackOf("grammar-01", content))
        assertEquals(LearnTrack.Tajweed, LearnTracks.trackOf("tajweed-11-first", content))
        assertNull(LearnTracks.trackOf("unknown", content))
    }

    @Test
    fun `a finished track has no next unit`() {
        val summary =
            LearnTracks.summary(
                LearnTrack.Grammar,
                input(done = setOf("grammar-01", "grammar-02")),
            )

        assertNull(summary.next)
        assertEquals(2, summary.doneCount)
    }

    private fun readingContent(): CourseContent {
        fun lesson(
            id: String,
            course: String,
            order: Int,
            part: Int? = null,
            letter: String? = null,
        ): String {
            val block =
                letter
                    ?.let { """{"type":"letter","letter":"$it","clip":"qaida-01/001"}""" }
                    .orEmpty()
            val reading = """{"kind":"screen","title":"T","blocks":[$block]}"""
            val partTitle = if (letter == null) "null" else "\"The letters\""
            return """{"id":"$id","course":"$course","part":$part,"order":$order,"introducedBy":[],
                "licence":"x","reviewed":false,"languages":{"en":
                {"title":"$id","partTitle":$partTitle,"screens":[$reading]}}}"""
        }
        val json =
            """{"formatVersion":1,"references":[],"lessons":[
            ${lesson("letters-03", "letters", 1, part = 2)},
            ${lesson("letters-01", "letters", 1, part = 1, letter = "ا")},
            ${lesson("letters-02", "letters", 2, part = 1, letter = "ب")},
            ${lesson("grammar-02", "grammar", 2)},
            ${lesson("grammar-01", "grammar", 1)},
            ${lesson("tajweed-12-second", "tajweed", 12)},
            ${lesson("tajweed-11-first", "tajweed", 11)}]}"""
        return CourseContentReader.parse(json)
    }
}
