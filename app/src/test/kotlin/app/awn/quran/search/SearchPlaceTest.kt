package app.awn.quran.search

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchPlaceTest {

    private val chapters =
        listOf(
            Chapter(1, "", "Al-Fatihah", null, 7, "makkah", false),
            Chapter(2, "", "Al-Baqarah", null, 286, "madinah", true),
        )

    @Test
    fun aNumberIsAPageOfThePrint() {
        assertEquals(255, pageNumberIn("255", pageCount = 604))
        assertEquals(255, pageNumberIn(" ২৫৫ ", pageCount = 604))
        assertNull(pageNumberIn("605", pageCount = 604))
        assertNull(pageNumberIn("0", pageCount = 604))
        assertNull(pageNumberIn("patience", pageCount = 604))
    }

    @Test
    fun twoNumbersAreAnAyah() {
        assertEquals(AyahRef(2, 255), ayahReferenceIn("2:255", chapters))
        assertEquals(AyahRef(2, 255), ayahReferenceIn("2 255", chapters))
        assertEquals(AyahRef(2, 255), ayahReferenceIn("٢:٢٥٥", chapters))
    }

    @Test
    fun anAyahTheQuranDoesNotHaveIsNoPlace() {
        assertNull(ayahReferenceIn("1:8", chapters))
        assertNull(ayahReferenceIn("115:1", chapters))
        assertNull(ayahReferenceIn("2:", chapters))
    }
}
