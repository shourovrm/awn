package app.awn.quran.feature.hifz

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.core.data.fsrs.FsrsCard
import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.hifz.data.HifzDatabase
import app.awn.quran.feature.hifz.data.HifzRepository
import app.awn.quran.feature.hifz.method.AssignmentGenerator
import app.awn.quran.feature.hifz.method.AyahFirmness
import app.awn.quran.feature.hifz.method.DayAssignment
import app.awn.quran.feature.hifz.method.DueRevision
import app.awn.quran.feature.hifz.method.LessonPlanner
import app.awn.quran.feature.hifz.method.LessonSize
import app.awn.quran.feature.hifz.method.PageRecord
import app.awn.quran.feature.hifz.method.PageStatus
import app.awn.quran.feature.hifz.method.RevisionSpacing
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Hifz follows the study day of Words: a day starts at 04:00 in the user's zone. Asia/Dhaka is used
 * because it is not UTC, so a rule that reads the wrong zone fails here.
 */
@RunWith(RobolectricTestRunner::class)
class HifzStudyDayTest {

    private val dhaka: ZoneId = ZoneId.of("Asia/Dhaka")
    private val table = smallTable()
    private var nowMillis = 0L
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
        repository = HifzRepository(database, clock = { nowMillis }, zone = { dhaka })
    }

    @After
    fun close() {
        database.close()
    }

    /** The instant [hour]:[minute] on [day] in Dhaka. */
    private fun at(day: LocalDate, hour: Int, minute: Int): Long =
        ZonedDateTime.of(day, LocalTime.of(hour, minute), dhaka).toInstant().toEpochMilli()

    private suspend fun finishFirstLesson() {
        val part =
            checkNotNull(
                LessonPlanner.nextPart(table, LessonSize.OnePage, ayah(1)) {
                    PageStatus.NotStarted
                },
            )
        val firmness = table.allAyahs.filter { it in part.first..part.last }
        repository.finishLesson(
            table,
            part,
            firmness.associateWith { AyahFirmness.Firm },
            durationMillis = 60_000L,
        )
    }

    private suspend fun assignmentNow(): DayAssignment {
        val today = repository.today()
        return AssignmentGenerator.generate(
            checkNotNull(repository.plan()),
            table,
            repository.records(),
            repository.observeFinishedOn(today).first(),
            today,
            dhaka,
        )
    }

    @Test
    fun aSaveAt0330BelongsToThePreviousDay() = runBlocking {
        nowMillis = at(testDay, 3, 30)
        repository.savePlan(planOf())
        assertEquals(testDay.minusDays(1), repository.today())

        finishFirstLesson()

        assertEquals(1, repository.observeFinishedOn(testDay.minusDays(1)).first().size)
        assertEquals(0, repository.observeFinishedOn(testDay).first().size)
        assertEquals(testDay.minusDays(1), repository.records().getValue(1).learnedOn)
    }

    @Test
    fun theDayChangesAtFourNotAtMidnight() {
        nowMillis = at(testDay, 0, 30)
        assertEquals(testDay.minusDays(1), repository.today())

        nowMillis = at(testDay, 4, 0)
        assertEquals(testDay, repository.today())
    }

    @Test
    fun recentPagesAndThePlanAgreeOnTheStudyDay() = runBlocking {
        nowMillis = at(testDay, 3, 30)
        repository.savePlan(planOf())
        finishFirstLesson()

        // Still the 9th study day at 03:30 on the 10th: the page was taught today, so not yet.
        assertNull(assignmentNow().recent)

        nowMillis = at(testDay, 4, 0)
        assertEquals(listOf(1), assignmentNow().recent?.pages)
        assertEquals(testDay.minusDays(1), repository.records().getValue(1).learnedOn)
    }

    @Test
    fun aDueTimeBeforeFourBelongsToTheDayBeforeInTheSameZone() {
        val dueAt0200 = at(testDay, 2, 0)
        val record =
            PageRecord(
                page = 1,
                status = PageStatus.Memorised,
                card =
                    FsrsCard(
                        state = FsrsState.Review,
                        stability = 5.0,
                        difficulty = 5.0,
                        dueMillis = dueAt0200,
                        lastReviewMillis = null,
                    ),
            )

        val due = DueRevision(RevisionSpacing.Adaptive, testDay, dhaka).nextDayOf(record)

        assertEquals(testDay.minusDays(1), due)
    }
}
