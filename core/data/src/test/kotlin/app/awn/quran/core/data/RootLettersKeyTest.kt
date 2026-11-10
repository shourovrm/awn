package app.awn.quran.core.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RootLettersKeyTest {

    @Test
    fun spacesVowelSignsAndTatweelAreDropped() {
        assertEquals("رحم", rootLettersKey("ر ح م"))
        assertEquals("رحم", rootLettersKey("رَحِمَ"))
        assertEquals("رحم", rootLettersKey("رـحـم"))
    }

    @Test
    fun everyAlefFormIsTheSameLetter() {
        assertEquals(rootLettersKey("ابي"), rootLettersKey("أبي"))
        assertEquals(rootLettersKey("ابي"), rootLettersKey("إبي"))
        assertEquals(rootLettersKey("ابي"), rootLettersKey("آبي"))
    }
}
