package app.awn.quran.feature.hifz.method

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Where known pages start on fixed steps when the user switches to them. The steps only advance
 * under fixed steps, so a page's step is set from the gap it already has.
 */
object FixedStepsSwitch {

    /**
     * The step of [record] on the switch: the last step whose interval is not longer than the gap
     * from its last revision to its due day. A page without a revision or a due day starts at 0.
     */
    fun stepOf(record: PageRecord, stepDays: List<Int>, today: LocalDate, zone: ZoneId): Int {
        val lastRevised = record.lastRevisedOn
        val due = DueRevision(RevisionSpacing.Adaptive, today, zone).nextDayOf(record)
        if (lastRevised == null || due == null) return 0
        val gap = ChronoUnit.DAYS.between(lastRevised, due)
        return stepDays.indices.lastOrNull { stepDays[it] <= gap } ?: 0
    }

    /** [records] with each known page moved to its step on the switch; other pages are kept. */
    fun recordsOnSwitch(
        records: Map<Int, PageRecord>,
        stepDays: List<Int>,
        today: LocalDate,
        zone: ZoneId,
    ): Map<Int, PageRecord> = records.mapValues { (_, record) ->
        if (record.status.isKnown) {
            record.copy(spacingStep = stepOf(record, stepDays, today, zone))
        } else {
            record
        }
    }
}
