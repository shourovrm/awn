package app.awn.quran.feature.hifz

import app.awn.quran.core.data.fsrs.FsrsCard
import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.hifz.method.HifzProgress
import app.awn.quran.feature.hifz.method.MistakeRecord
import app.awn.quran.feature.hifz.method.MistakeType
import app.awn.quran.feature.hifz.method.PageRecord
import app.awn.quran.feature.hifz.method.PageStatus
import app.awn.quran.feature.hifz.method.PageTable
import app.awn.quran.feature.hifz.method.PartGrade
import app.awn.quran.feature.hifz.method.WeakSpot
import app.awn.quran.feature.hifz.method.WeakSpots
import org.junit.Assert.assertEquals
import org.junit.Test

class HifzProgressTest {

    private val table = smallTable()

    @Test
    fun theMapHasOneRowPerJuzWithOneStatusPerPageAndCountsKnownPages() {
        val records =
            mapOf(
                1 to PageRecord(1, PageStatus.Solid),
                6 to PageRecord(6, PageStatus.Memorised),
                7 to PageRecord(7, PageStatus.Learning),
            )

        val map = HifzProgress.map(table, records)

        assertEquals(listOf(1, 2), map.rows.map { it.juz })
        assertEquals(listOf(1, 7), map.rows.map { it.firstPage })
        assertEquals(6, map.rows[0].statuses.size)
        assertEquals(PageStatus.Solid, map.rows[0].statuses.first())
        assertEquals(PageStatus.Memorised, map.rows[0].statuses.last())
        assertEquals(PageStatus.Learning, map.rows[1].statuses.first())
        assertEquals(2, map.memorisedPages)
        assertEquals(12, map.pageCount)
    }

    @Test
    fun aJuzIsTheJuzOfThePagesFirstAyah() {
        val real =
            PageTable.fromPages(
                listOf(listOf(ayah(1)), listOf(app.awn.quran.core.data.AyahRef(2, 142))),
            )

        assertEquals(1, real.juzOf(1))
        assertEquals(2, real.juzOf(2))
    }

    /** Old print: 1-4, 5-8, 9-12. New print breaks one ayah later: 1-5, 6-10, 11-12. */
    private val oldPrint =
        PageTable(
            listOf((1..4).map(::ayah), (5..8).map(::ayah), (9..12).map(::ayah)),
            listOf(1, 1, 1),
        )
    private val newPrint =
        PageTable(
            listOf((1..5).map(::ayah), (6..10).map(::ayah), (11..12).map(::ayah)),
            listOf(1, 1, 1),
        )

    @Test
    fun eachOldPageGoesToTheNewPageThatHoldsItsFirstAyah() {
        // Old page 2 starts at ayah 5, which is on new page 1; old page 3 starts at ayah 9.
        assertEquals(
            mapOf(1 to 1, 2 to 1, 3 to 2),
            HifzProgress.pageMap(oldPrint, newPrint),
        )
    }

    @Test
    fun whenTwoOldPagesLandOnOneNewPageTheWeakerRecordStays() {
        val records =
            mapOf(
                1 to PageRecord(1, PageStatus.Solid),
                2 to PageRecord(2, PageStatus.Memorised),
                3 to PageRecord(3, PageStatus.Learning),
            )

        val moved = HifzProgress.remapRecords(records, HifzProgress.pageMap(oldPrint, newPrint))

        assertEquals(PageRecord(1, PageStatus.Memorised), moved.getValue(1))
        assertEquals(PageRecord(2, PageStatus.Learning), moved.getValue(2))
        assertEquals(setOf(1, 2), moved.keys)
    }

    @Test
    fun whenTwoRecordsHaveTheSameStatusTheOneDueFirstStays() {
        fun memorised(page: Int, dueMillis: Long) =
            PageRecord(
                page,
                PageStatus.Memorised,
                card =
                    FsrsCard(
                        state = FsrsState.Review,
                        stability = 5.0,
                        difficulty = 5.0,
                        dueMillis = dueMillis,
                        lastReviewMillis = null,
                    ),
            )
        val records = mapOf(1 to memorised(1, 9_000L), 2 to memorised(2, 4_000L))

        val moved = HifzProgress.remapRecords(records, mapOf(1 to 1, 2 to 1))

        assertEquals(4_000L, moved.getValue(1).card?.dueMillis)
    }

    @Test
    fun aSessionsPagesAndGradesMoveWithThePagesAndTheWeakerGradeStays() {
        val pageMap = mapOf(1 to 1, 2 to 1, 3 to 2)

        assertEquals(listOf(1, 2), HifzProgress.remapPages(listOf(2, 3), pageMap))
        assertEquals(
            mapOf(1 to PartGrade.Hard, 2 to PartGrade.Good),
            HifzProgress.remapGrades(
                mapOf(1 to PartGrade.Good, 2 to PartGrade.Hard, 3 to PartGrade.Good),
                pageMap,
            ),
        )
    }

    @Test
    fun aCleanReciteSuggestsGoodAndMistakesLowerIt() {
        assertEquals(PartGrade.Good, HifzProgress.suggestedGrade(0, 5))
        assertEquals(PartGrade.Hard, HifzProgress.suggestedGrade(3, 5))
        assertEquals(PartGrade.Forgot, HifzProgress.suggestedGrade(6, 5))
    }

    @Test
    fun oneWrongWordPerAyahIsStillHardAndOneMoreIsForgot() {
        assertEquals(PartGrade.Hard, HifzProgress.suggestedGrade(5, 5))
        assertEquals(PartGrade.Forgot, HifzProgress.suggestedGrade(6, 5))
    }

    @Test
    fun aWeakSpotNeedsTheSameMistakeTwiceAndTheWorstComeFirst() {
        val mistakes =
            listOf(
                MistakeRecord(ayah(155), MistakeType.Skipped, 1),
                MistakeRecord(ayah(155), MistakeType.Skipped, 2),
                MistakeRecord(ayah(155), MistakeType.Skipped, 3),
                MistakeRecord(ayah(149), MistakeType.OtherWord, 4),
                MistakeRecord(ayah(149), MistakeType.OtherWord, 5),
                MistakeRecord(ayah(150), MistakeType.Skipped, 6),
                MistakeRecord(ayah(150), MistakeType.OtherWord, 7),
            )

        val spots = WeakSpots.of(mistakes)

        assertEquals(
            listOf(
                WeakSpot(ayah(155), MistakeType.Skipped, 3),
                WeakSpot(ayah(149), MistakeType.OtherWord, 2),
            ),
            spots,
        )
    }
}
