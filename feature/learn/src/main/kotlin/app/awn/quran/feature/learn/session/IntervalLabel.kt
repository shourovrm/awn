package app.awn.quran.feature.learn.session

import app.awn.quran.core.data.fsrs.StudyDay
import java.time.ZoneId
import kotlin.math.roundToLong

/** The unit an interval under a rating button is written in. */
enum class IntervalUnit {
    Minute,
    Day,
    Week,
    Month,
    Year,
}

/** A whole number of [unit]s: 10 min, 1 d, 4 d, 2 wk, 3 mo, 1 yr. */
data class IntervalLabel(val count: Int, val unit: IntervalUnit) {

    companion object {
        private const val DAYS_PER_WEEK = 7
        private const val DAYS_PER_MONTH = 30
        private const val DAYS_PER_YEAR = 365
        private const val MILLIS_PER_MINUTE = 60_000.0
        private const val MILLIS_PER_HALF_DAY = 12L * 60 * 60 * 1000

        /**
         * The wait from [nowMillis] to [dueMillis] in the largest unit that fits. Under 12 hours it
         * is minutes, rounded and at least one. A longer wait counts study days, at least one.
         */
        fun between(nowMillis: Long, dueMillis: Long, zone: ZoneId): IntervalLabel {
            val waitMillis = dueMillis - nowMillis
            if (waitMillis < MILLIS_PER_HALF_DAY) {
                val minutes = (waitMillis / MILLIS_PER_MINUTE).roundToLong()
                return IntervalLabel(minutes.coerceAtLeast(1).toInt(), IntervalUnit.Minute)
            }
            val days = StudyDay.daysBetween(nowMillis, dueMillis, zone).coerceAtLeast(1)
            return ofDays(days.toInt())
        }

        /** The largest unit that fits [days] at least once, rounded down; under a week is days. */
        private fun ofDays(days: Int): IntervalLabel =
            when {
                days >= DAYS_PER_YEAR -> IntervalLabel(days / DAYS_PER_YEAR, IntervalUnit.Year)
                days >= DAYS_PER_MONTH -> IntervalLabel(days / DAYS_PER_MONTH, IntervalUnit.Month)
                days >= DAYS_PER_WEEK -> IntervalLabel(days / DAYS_PER_WEEK, IntervalUnit.Week)
                else -> IntervalLabel(days, IntervalUnit.Day)
            }
    }
}
