package app.awn.quran.core.data.fsrs

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * The day a review belongs to. A day starts at 04:00 local time, so a review a little after
 * midnight still belongs to the evening it continues.
 */
object StudyDay {
    const val START_HOUR = 4

    fun of(instant: Instant, zone: ZoneId): LocalDate =
        LocalDateTime.ofInstant(instant, zone).minusHours(START_HOUR.toLong()).toLocalDate()

    fun startOf(day: LocalDate, zone: ZoneId): Instant =
        day.atTime(START_HOUR, 0).atZone(zone).toInstant()

    /** Whole study days from [fromMillis] to [toMillis]; 0 when both fall on one study day. */
    fun daysBetween(fromMillis: Long, toMillis: Long, zone: ZoneId): Long {
        val fromDay = of(Instant.ofEpochMilli(fromMillis), zone)
        val toDay = of(Instant.ofEpochMilli(toMillis), zone)
        return ChronoUnit.DAYS.between(fromDay, toDay)
    }
}
