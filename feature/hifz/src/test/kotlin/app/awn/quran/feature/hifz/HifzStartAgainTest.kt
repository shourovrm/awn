package app.awn.quran.feature.hifz

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.feature.hifz.data.HifzDatabase
import app.awn.quran.feature.hifz.data.HifzRepository
import app.awn.quran.feature.hifz.method.AyahFirmness
import app.awn.quran.feature.hifz.method.LessonPlanner
import app.awn.quran.feature.hifz.method.MistakeRecord
import app.awn.quran.feature.hifz.method.MistakeType
import app.awn.quran.feature.hifz.method.PageStatus
import app.awn.quran.feature.hifz.method.PartGrade
import app.awn.quran.feature.hifz.method.PartKind
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** "Start again" forgets what the user learned but keeps the method and its settings. */
@RunWith(RobolectricTestRunner::class)
class HifzStartAgainTest {

    private lateinit var database: HifzDatabase
    private lateinit var repository: HifzRepository
    private val nowMillis = testDay.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Before
    fun open() {
        database =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    HifzDatabase::class.java,
                )
                .allowMainThreadQueries()
                .build()
        repository = HifzRepository(database, clock = { nowMillis }, zone = { ZoneOffset.UTC })
    }

    @After
    fun close() {
        database.close()
    }

    /** A lesson, a revision of its page and one mistake. */
    private suspend fun study() {
        repository.savePlan(planOf(cursor = ayah(1)))
        val table = smallTable()
        val part = LessonPlanner.partBetween(table, ayah(1), ayah(4))
        val answers =
            table.allAyahs
                .filter { it in part.first..part.last }
                .associateWith { AyahFirmness.Firm }
        repository.finishLesson(table, part, answers, durationMillis = 60_000L)
        repository.finishRevision(PartKind.Old, listOf(1), mapOf(1 to PartGrade.Good), 60_000L)
        repository.recordMistakes(
            listOf(MistakeRecord(ayah(2), MistakeType.Skipped, nowMillis)),
        )
    }

    @Test
    fun clearingForgetsTheStudyAndPutsThePlanBackToTheStart() = runBlocking {
        study()
        val before = repository.plan()!!

        repository.clearStudy(ayah(1))

        assertEquals(before.copy(cursor = ayah(1), startedOn = testDay), repository.plan())
        assertTrue(repository.records().isEmpty())
        assertTrue(repository.observeJournalFrom(testDay.minusDays(30)).first().isEmpty())
        assertTrue(repository.observeLatestAnswers().first().isEmpty())
        assertTrue(repository.observeMistakesSince(0).first().isEmpty())
    }

    @Test
    fun restoringPutsEverythingBackAsItWas() = runBlocking {
        study()
        val plan = repository.plan()
        val records = repository.records()
        val journal = repository.observeJournalFrom(testDay.minusDays(30)).first()
        val answers = repository.observeLatestAnswers().first()
        val mistakes = repository.observeMistakesSince(0).first()

        repository.restoreStudy(repository.clearStudy(ayah(1)))

        assertEquals(plan, repository.plan())
        assertEquals(records, repository.records())
        assertEquals(PageStatus.Memorised, repository.records().getValue(1).status)
        assertEquals(journal, repository.observeJournalFrom(testDay.minusDays(30)).first())
        assertEquals(answers, repository.observeLatestAnswers().first())
        assertEquals(mistakes, repository.observeMistakesSince(0).first())
    }

    @Test
    fun clearingWithoutAPlanMakesNone() = runBlocking {
        repository.clearStudy(ayah(1))

        assertNull(repository.plan())
    }
}
