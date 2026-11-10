package app.awn.quran.feature.hifz

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.feature.hifz.data.HifzDatabase
import app.awn.quran.feature.hifz.data.HifzRepository
import app.awn.quran.feature.hifz.method.HifzProgress
import app.awn.quran.feature.hifz.method.PageLayoutFamily
import app.awn.quran.feature.hifz.method.PageStatus
import app.awn.quran.feature.hifz.method.PageTable
import app.awn.quran.feature.hifz.method.PartGrade
import app.awn.quran.feature.hifz.method.PartKind
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Changing the Hifz print moves the records, the saved parts and the plan together. */
@RunWith(RobolectricTestRunner::class)
class HifzPrintMoveTest {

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
    private lateinit var database: HifzDatabase
    private lateinit var repository: HifzRepository

    @Before
    fun open() {
        database =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    HifzDatabase::class.java,
                )
                .allowMainThreadQueries()
                .build()
        repository =
            HifzRepository(
                database,
                clock = { testDay.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli() },
                zone = { ZoneOffset.UTC },
            )
    }

    @After
    fun close() {
        database.close()
    }

    @Test
    fun savedRevisionPagesAreMovedToTheNewPagesAndTheWeakerGradeStays() = runBlocking {
        repository.savePlan(planOf())
        repository.markPages(1..3, PageStatus.Memorised)
        repository.finishRevision(
            PartKind.Old,
            listOf(2, 3),
            mapOf(2 to PartGrade.Good, 3 to PartGrade.Hard),
            60_000L,
        )

        val pageMap = HifzProgress.pageMap(oldPrint, newPrint)
        repository.movePrint(
            planOf().copy(printLayout = PageLayoutFamily.Madani1405),
            pageMap,
        )

        val saved = repository.observeFinishedOn(testDay).first().single()
        assertEquals(listOf(1, 2), saved.pages)
        assertEquals(listOf(1, 2), saved.gradedPages)
        assertEquals(PageLayoutFamily.Madani1405, repository.plan()?.printLayout)
    }

    @Test
    fun theRecordsOfTheOldPagesFollowTheirNewPages() = runBlocking {
        repository.savePlan(planOf())
        repository.markPages(1..3, PageStatus.Memorised)

        repository.movePrint(
            planOf().copy(printLayout = PageLayoutFamily.Madani1405),
            HifzProgress.pageMap(oldPrint, newPrint),
        )

        assertEquals(setOf(1, 2), repository.records().keys)
    }
}
