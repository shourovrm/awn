package app.awn.quran.feature.hifz.method

import app.awn.quran.core.data.fsrs.FsrsCard
import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.core.data.fsrs.FsrsScheduler
import app.awn.quran.core.data.fsrs.FsrsState
import java.time.LocalDate

/** What marking a page by hand ("Mark what I know", the map's page sheet) writes. */
object PageMarking {
    private const val MILLIS_PER_DAY = 86_400_000L
    private const val SOLID_DIFFICULTY = 5.0

    /** Pages marked together come back over at most this many days, not all on one day. */
    const val SPREAD_DAYS = 30

    /**
     * The record a page has once the user marks it [status]. Marking never erases memory: a page
     * with a card keeps its card, dates and spacing step, and only its status changes. Learning
     * restarts the recent window from [today], so the page is revised from tomorrow and stays
     * recent until graded. A page without a card starts one when it becomes known: Memorised as one
     * Good review, Solid at three weeks, first due in [firstRevisionInDays] when given. Such a page
     * has no learned day, so it is an old page and never floods the recent revision.
     */
    // The page, its new state, the day, the time, its old record and its first day belong together.
    @Suppress("LongParameterList")
    fun markPage(
        page: Int,
        status: PageStatus,
        today: LocalDate,
        nowMillis: Long,
        existing: PageRecord? = null,
        firstRevisionInDays: Int? = null,
        scheduler: FsrsScheduler = PageProgressRules.dailyScheduler(),
    ): PageRecord {
        val base = existing ?: PageRecord(page, PageStatus.NotStarted)
        return when {
            status == PageStatus.NotStarted -> PageRecord(page, PageStatus.NotStarted)
            status == PageStatus.Learning -> base.copy(status = status, learnedOn = today)
            base.card != null -> relabel(base, status, nowMillis)
            else -> remember(base, status, nowMillis, firstRevisionInDays, scheduler)
        }
    }

    /**
     * The first revision day of page [index] of [count] marked together, from 1 to [SPREAD_DAYS].
     */
    fun spreadDays(index: Int, count: Int): Int = 1 + index * minOf(count, SPREAD_DAYS) / count

    private fun relabel(existing: PageRecord, status: PageStatus, nowMillis: Long): PageRecord {
        val stability = existing.card?.stability ?: 0.0
        val needsSolidMemory =
            status == PageStatus.Solid && stability < PageProgressRules.SOLID_STABILITY_DAYS
        return if (needsSolidMemory) existing.copy(status = status, card = solidCard(nowMillis))
        else existing.copy(status = status)
    }

    private fun remember(
        base: PageRecord,
        status: PageStatus,
        nowMillis: Long,
        firstRevisionInDays: Int?,
        scheduler: FsrsScheduler,
    ): PageRecord {
        val card =
            when (status) {
                PageStatus.Solid -> solidCard(nowMillis)
                else ->
                    scheduler.reviewCard(scheduler.newCard(nowMillis), FsrsRating.Good, nowMillis)
            }
        val firstDue =
            if (firstRevisionInDays == null) card
            else card.copy(dueMillis = nowMillis + firstRevisionInDays * MILLIS_PER_DAY)
        return base.copy(status = status, card = firstDue, learnedOn = null)
    }

    private fun solidCard(nowMillis: Long): FsrsCard =
        FsrsCard(
            state = FsrsState.Review,
            stability = PageProgressRules.SOLID_STABILITY_DAYS,
            difficulty = SOLID_DIFFICULTY,
            dueMillis =
                nowMillis + PageProgressRules.SOLID_STABILITY_DAYS.toLong() * MILLIS_PER_DAY,
            lastReviewMillis = nowMillis,
        )
}
