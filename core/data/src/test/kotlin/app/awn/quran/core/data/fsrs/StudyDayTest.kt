package app.awn.quran.core.data.fsrs

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class StudyDayTest {

    private val utc = ZoneOffset.UTC

    private fun millisAt(text: String): Long = Instant.parse(text).toEpochMilli()

    @Test
    fun aReviewAt0359BelongsToThePreviousDay() {
        val day = StudyDay.of(Instant.parse("2026-10-21T03:59:00Z"), utc)

        assertEquals(LocalDate.of(2026, 10, 20), day)
    }

    @Test
    fun aReviewAt0400BelongsToTheNewDay() {
        val day = StudyDay.of(Instant.parse("2026-10-21T04:00:00Z"), utc)

        assertEquals(LocalDate.of(2026, 10, 21), day)
    }

    @Test
    fun aDayStartsAtFourInTheMorning() {
        val start = StudyDay.startOf(LocalDate.of(2026, 10, 21), utc)

        assertEquals(Instant.parse("2026-10-21T04:00:00Z"), start)
    }

    @Test
    fun reviewsAfterMidnightAndBeforeFourAreOneStudyDay() {
        val days =
            StudyDay.daysBetween(
                millisAt("2026-10-19T23:00:00Z"),
                millisAt("2026-10-20T02:00:00Z"),
                utc,
            )

        assertEquals(0L, days)
    }

    @Test
    fun reviewsSpanningFourInTheMorningAreOneStudyDayApart() {
        val days =
            StudyDay.daysBetween(
                millisAt("2026-10-19T23:00:00Z"),
                millisAt("2026-10-20T08:00:00Z"),
                utc,
            )

        assertEquals(1L, days)
    }

    @Test
    fun aDayWithDaylightSavingIsStillOneStudyDay() {
        // On 8 March 2026 New York springs forward, so the 24 hours from 10:00 to 10:00 are 23
        // hours long. Counting whole 24-hour periods would give 0 here.
        val newYork = ZoneId.of("America/New_York")
        val days =
            StudyDay.daysBetween(
                millisAt("2026-03-07T15:00:00Z"),
                millisAt("2026-03-08T14:00:00Z"),
                newYork,
            )

        assertEquals(1L, days)
    }
}
