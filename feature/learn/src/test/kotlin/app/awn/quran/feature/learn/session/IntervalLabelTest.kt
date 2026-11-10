package app.awn.quran.feature.learn.session

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class IntervalLabelTest {

    private val nowMillis = 1_800_000_000_000L

    private fun waitOf(seconds: Long): IntervalLabel =
        IntervalLabel.between(nowMillis, nowMillis + seconds * 1000, ZoneOffset.UTC)

    @Test
    fun sixtySecondsIsOneMinute() {
        assertEquals(IntervalLabel(1, IntervalUnit.Minute), waitOf(60))
    }

    @Test
    fun tenMinutesIsTenMinutes() {
        assertEquals(IntervalLabel(10, IntervalUnit.Minute), waitOf(10 * 60))
    }

    @Test
    fun elevenHoursIsStillMinutes() {
        assertEquals(IntervalLabel(660, IntervalUnit.Minute), waitOf(11 * 60 * 60))
    }

    @Test
    fun fourDaysIsFourDays() {
        assertEquals(IntervalLabel(4, IntervalUnit.Day), waitOf(4 * 24 * 60 * 60))
    }

    @Test
    fun fourteenDaysIsTwoWeeks() {
        assertEquals(IntervalLabel(2, IntervalUnit.Week), waitOf(14 * 24 * 60 * 60))
    }

    @Test
    fun ninetyDaysIsThreeMonths() {
        assertEquals(IntervalLabel(3, IntervalUnit.Month), waitOf(90 * 24 * 60 * 60))
    }
}
