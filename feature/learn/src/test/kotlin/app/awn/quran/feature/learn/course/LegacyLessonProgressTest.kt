package app.awn.quran.feature.learn.course

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyLessonProgressTest {

    private val unitOfLegacyLesson =
        mapOf(
            "makharij" to "tajweed-11-where-letters-are-made",
            "sifat" to "tajweed-11-where-letters-are-made",
            "raa" to "tajweed-12-heavy-and-light-letters",
            "lam-of-allah" to "tajweed-12-heavy-and-light-letters",
            "noon-sakinah-tanween" to "tajweed-13-noon-saakin-and-tanween",
            "meem-sakinah" to "tajweed-14-meem-saakin",
            "ghunnah" to "tajweed-15-nasal-sound",
            "qalqalah" to "tajweed-16-echo-letters",
            "madd-natural" to "tajweed-17-long-vowels-held-longer",
            "madd-extended" to "tajweed-17-long-vowels-held-longer",
            "hamzat-al-wasl" to "tajweed-18-stopping-and-starting",
            "waqf-signs" to "tajweed-19-stop-signs",
        )

    private val oldGrammarAndBasics =
        setOf(
            "basics-01-reading-direction",
            "basics-02-three-letter-roots",
            "basics-03-definite-article",
            "basics-04-attached-words",
            "grammar-03-pronoun-endings",
            "grammar-04-noun-verb-particle",
            "grammar-05-pronouns",
            "grammar-06-this-and-that",
            "grammar-07-who-and-what",
            "grammar-08-in-on-from",
            "grammar-09-past-tense",
            "grammar-10-present-tense",
            "grammar-11-commands",
            "grammar-12-not-and-never",
            "grammar-13-one-two-many",
            "grammar-14-masculine-feminine",
            "grammar-15-questions",
        )

    @Test
    fun `finishing every older lesson of a unit finishes the unit`() {
        val legacyLessonsByUnit = unitOfLegacyLesson.entries.groupBy({ it.value }, { it.key })

        legacyLessonsByUnit.forEach { (unit, legacyLessons) ->
            val result = LegacyLessonProgress.withCarriedOver(legacyLessons.toSet())

            assertTrue("$legacyLessons should finish $unit", unit in result)
        }
    }

    @Test
    fun `an older reading unit finishes no Averroes unit`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("letters-03-short-vowels"))

        assertEquals(setOf("letters-03-short-vowels"), result)
    }

    @Test
    fun `the one long letters lesson finishes the ten short ones`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("letters-01-all-letters"))

        assertEquals(
            10,
            result.count { it.startsWith("letters-01-") && it != "letters-01-all-letters" },
        )
        assertTrue("letters-01-10-all-letters-mixed" in result)
    }

    @Test
    fun `a unit that covers two older lessons needs both`() {
        val onlyOne = LegacyLessonProgress.withCarriedOver(setOf("makharij"))
        val both = LegacyLessonProgress.withCarriedOver(setOf("makharij", "sifat"))

        assertFalse("tajweed-11-where-letters-are-made" in onlyOne)
        assertTrue("tajweed-11-where-letters-are-made" in both)
    }

    @Test
    fun `other lessons and the older ids stay as they are`() {
        val done = setOf("letters-01", "basics-01-reading-direction", "ghunnah")

        val result = LegacyLessonProgress.withCarriedOver(done)

        assertEquals(done + "tajweed-15-nasal-sound", result)
    }

    @Test
    fun `no progress carries nothing over`() {
        assertEquals(emptySet<String>(), LegacyLessonProgress.withCarriedOver(emptySet()))
    }

    @Test
    fun `finishing an older lesson finishes the new unit that replaces its unit`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("makharij", "sifat"))

        assertTrue("tajweed-12-makharij-review" in result)
    }

    @Test
    fun `one older unit finishes every new unit that replaces it`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("raa", "lam-of-allah"))

        assertTrue("tajweed-13-the-word-allah" in result)
        assertTrue("tajweed-16-heavy-and-light-ra" in result)
    }

    @Test
    fun `a new unit that replaces two older units needs both`() {
        val onlyNoon = LegacyLessonProgress.withCarriedOver(setOf("noon-sakinah-tanween"))
        val both =
            LegacyLessonProgress.withCarriedOver(setOf("noon-sakinah-tanween", "meem-sakinah"))

        assertFalse("tajweed-15-nun-and-mim-with-sukun" in onlyNoon)
        assertTrue("tajweed-15-nun-and-mim-with-sukun" in both)
    }

    @Test
    fun `a finished older unit id carries over to its new unit`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("tajweed-19-stop-signs"))

        assertEquals(setOf("tajweed-19-stop-signs", "tajweed-18-stop-signs"), result)
    }

    @Test
    fun `the nasal sound and echo letters units have no new unit`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("ghunnah", "qalqalah"))

        assertEquals(
            setOf("ghunnah", "qalqalah", "tajweed-15-nasal-sound", "tajweed-16-echo-letters"),
            result,
        )
    }

    @Test
    fun `finishing an older grammar lesson finishes the grammar lesson that covers it`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("grammar-03-pronoun-endings"))

        assertTrue("grammar-07-his-their-your-our-endings" in result)
    }

    @Test
    fun `a grammar lesson that covers two older lessons needs both`() {
        val onlyThis = LegacyLessonProgress.withCarriedOver(setOf("grammar-06-this-and-that"))
        val both =
            LegacyLessonProgress.withCarriedOver(
                setOf("grammar-06-this-and-that", "grammar-07-who-and-what"),
            )

        assertFalse("grammar-08-this-that-and-the-one-who" in onlyThis)
        assertTrue("grammar-08-this-that-and-the-one-who" in both)
    }

    @Test
    fun `the basics lessons map to the grammar lessons that cover them`() {
        val result =
            LegacyLessonProgress.withCarriedOver(
                setOf(
                    "basics-02-three-letter-roots",
                    "basics-03-definite-article",
                    "basics-04-attached-words",
                ),
            )

        assertTrue("grammar-13-three-letter-roots" in result)
        assertTrue("grammar-02-the-word-al-and-tanween" in result)
        assertTrue("grammar-03-small-words-joined-to-the-front" in result)
    }

    @Test
    fun `grammar lessons that replace no older lesson are never marked done`() {
        val everyOlderLesson = unitOfLegacyLesson.keys + oldGrammarAndBasics
        val result = LegacyLessonProgress.withCarriedOver(everyOlderLesson)

        assertFalse("grammar-10-two-nouns-together" in result)
        assertFalse("grammar-11-noun-and-describing-word" in result)
        assertFalse("grammar-12-sentences-with-no-verb" in result)
    }

    @Test
    fun `an earlier grammar lesson finishes the rules made from it`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("grammar-14-the-past-tense"))

        assertEquals(
            setOf(
                "grammar-14-the-past-tense",
                "grammar-he-did",
                "grammar-they-did",
                "grammar-i-you-we-did",
            ),
            result,
        )
    }

    @Test
    fun `the oldest grammar lessons finish the rules too`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("grammar-03-pronoun-endings"))

        assertTrue("grammar-his-her-their" in result)
    }

    @Test
    fun `a rule that teaches something new is never marked done`() {
        val result = LegacyLessonProgress.withCarriedOver(RULES_BY_EARLIER_LESSON.keys)

        assertFalse("grammar-was" in result)
        assertFalse("grammar-done-by-whom" in result)
    }

    @Test
    fun `the reading direction basics lesson finishes no grammar lesson`() {
        val result = LegacyLessonProgress.withCarriedOver(setOf("basics-01-reading-direction"))

        assertEquals(setOf("basics-01-reading-direction"), result)
    }
}
