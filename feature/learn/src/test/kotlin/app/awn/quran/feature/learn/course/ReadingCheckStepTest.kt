package app.awn.quran.feature.learn.course

import app.awn.quran.core.data.WordKey
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReadingCheckStepTest {

    private val content =
        CourseContentReader.parse(
            """{"formatVersion":1,"references":[],"lessons":[
            ${lesson("letters-01-01", part = 1, order = 1)},
            ${lesson("letters-01-02", part = 1, order = 2)},
            ${lesson("letters-03", part = 3, order = 1, partTitle = "Letter forms")},
            ${lesson("letters-08", part = 8, order = 1)}]}""",
        )

    private fun lesson(id: String, part: Int, order: Int, partTitle: String? = null): String {
        val partTitleJson = partTitle?.let { """"partTitle":"$it",""" }.orEmpty()
        return """{"id":"$id","course":"letters","part":$part,"order":$order,"afterSet":null,
            "licence":"x","reviewed":false,"languages":{"en":{"title":"$id",$partTitleJson
            "screens":[{"kind":"screen","title":"T",
            "blocks":[{"type":"paragraph","text":"x"}]}]}}}"""
    }

    @Test
    fun eachStepStartsReadingOnItsOwnPart() {
        assertEquals(listOf(1, 3, 8, 9, 10, 11), ReadingCheckStep.entries.map { it.startPart })
    }

    @Test
    fun theStepsAskTheirQuranWords() {
        assertEquals(
            listOf(
                null,
                WordKey(2, 29, 3),
                WordKey(112, 1, 4),
                WordKey(112, 1, 1),
                WordKey(2, 30, 2),
                WordKey(1, 2, 3),
            ),
            ReadingCheckStep.entries.map { it.word },
        )
    }

    @Test
    fun theStepsRunInOrderAndEnd() {
        assertEquals(ReadingCheckStep.ShortVowels, ReadingCheckStep.Letters.next())
        assertEquals(null, ReadingCheckStep.Shaddah.next())
    }

    @Test
    fun theLessonsOfEarlierPartsAreKnown() {
        assertEquals(
            listOf("letters-01-01", "letters-01-02", "letters-03"),
            lessonsBeforePart(content, 8),
        )
        assertEquals(emptyList<String>(), lessonsBeforePart(content, 1))
    }

    @Test
    fun aPartIsNamedByItsPartTitleOrItsOnlyLesson() {
        assertEquals("Letter forms", readingPartTitle(content, 3, "en"))
        assertEquals("letters-08", readingPartTitle(content, 8, "en"))
    }
}
