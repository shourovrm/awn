package app.awn.quran.feature.hifz

import app.awn.quran.feature.hifz.method.RevisionRound
import org.junit.Assert.assertEquals
import org.junit.Test

class RevisionRoundTest {

    @Test
    fun theRoundTakesTheOldPagesDividedByThePagesADayRoundedUp() {
        assertEquals(30, RevisionRound.daysFor(oldPages = 300, pagesADay = 10))
        assertEquals(7, RevisionRound.daysFor(oldPages = 300, pagesADay = 43))
        assertEquals(1, RevisionRound.daysFor(oldPages = 10, pagesADay = 10))
        assertEquals(0, RevisionRound.daysFor(oldPages = 0, pagesADay = 10))
    }

    @Test
    fun aRoundInDaysNeedsThePagesADayRoundedUp() {
        assertEquals(43, RevisionRound.pagesADayFor(oldPages = 300, roundDays = 7))
        assertEquals(20, RevisionRound.pagesADayFor(oldPages = 300, roundDays = 15))
        assertEquals(10, RevisionRound.pagesADayFor(oldPages = 300, roundDays = 30))
        assertEquals(0, RevisionRound.pagesADayFor(oldPages = 0, roundDays = 7))
    }

    @Test
    fun theTenPagesADayExampleTakesThirtyDaysWhateverCycleIsStored() {
        // The old setting said 7 days, which with 10 pages a day silently became 30. Now the
        // pages a day is the only choice, and the round it makes is stated.
        assertEquals(30, RevisionRound.daysFor(oldPages = 300, pagesADay = 10))
    }

    @Test
    fun aDayWithNoPagesIsRejected() {
        val failure = runCatching {
            RevisionRound.daysFor(oldPages = 300, pagesADay = 0)
        }
            .exceptionOrNull()

        assertEquals(IllegalArgumentException::class.java, failure?.javaClass)
    }
}
