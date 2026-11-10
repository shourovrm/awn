package app.awn.quran.feature.hifz.method

/**
 * The arithmetic of one round of old revision: every old page comes back once. The user chooses
 * pages a day, so the round length follows from that, and a round length gives the pages a day.
 */
object RevisionRound {

    /** The days one full round of [oldPages] takes at [pagesADay]; a part-filled day counts. */
    fun daysFor(oldPages: Int, pagesADay: Int): Int {
        require(pagesADay >= 1) { "A day needs at least one page, got $pagesADay." }
        return ceilDivide(oldPages, pagesADay)
    }

    /** The pages a day that a round of [oldPages] needs to finish in [roundDays] days. */
    fun pagesADayFor(oldPages: Int, roundDays: Int): Int {
        require(roundDays >= 1) { "A round takes at least one day, got $roundDays." }
        return ceilDivide(oldPages, roundDays)
    }

    private fun ceilDivide(count: Int, parts: Int): Int = (count + parts - 1) / parts
}
