package app.awn.quran.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JuzScrollTest {

    private val rows =
        listOf<IndexRow>(
            JuzHeading(juz = 1, startPage = 1),
            JuzHeading(juz = 2, startPage = 22),
        )

    @Test
    fun theTopOfTheTrackIsJuzOneAndTheBottomIsJuzThirty() {
        assertEquals(1, JuzScroll.juzAtFraction(0f))
        assertEquals(30, JuzScroll.juzAtFraction(1f))
    }

    @Test
    fun aFingerPastTheEndsStaysOnTheFirstAndLastJuz() {
        assertEquals(1, JuzScroll.juzAtFraction(-0.4f))
        assertEquals(30, JuzScroll.juzAtFraction(3f))
    }

    @Test
    fun everyJuzIsFoundAtItsOwnPositionOnTheTrack() {
        for (juz in 1..30) {
            assertEquals(juz, JuzScroll.juzAtFraction(JuzScroll.fractionOfJuz(juz)))
        }
    }

    @Test
    fun theCurrentJuzIsThatOfTheFirstVisibleRow() {
        assertEquals(1, JuzScroll.currentJuz(rows, firstVisibleRow = 0))
        assertEquals(2, JuzScroll.currentJuz(rows, firstVisibleRow = 1))
    }

    @Test
    fun aListScrolledAboveItsFirstRowIsOnJuzOneAndPastItsEndOnTheLast() {
        assertEquals(1, JuzScroll.currentJuz(rows, firstVisibleRow = -3))
        assertEquals(2, JuzScroll.currentJuz(rows, firstVisibleRow = 9))
        assertNull(JuzScroll.currentJuz(emptyList(), firstVisibleRow = 0))
    }
}
