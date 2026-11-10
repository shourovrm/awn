package app.awn.quran.feature.hifz

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.Word
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import app.awn.quran.feature.hifz.data.HifzDatabase
import app.awn.quran.feature.hifz.data.HifzRepository
import app.awn.quran.feature.hifz.method.AyahFirmness
import app.awn.quran.feature.hifz.method.HifzMethodId
import app.awn.quran.feature.hifz.method.PageLayoutFamily
import app.awn.quran.feature.hifz.method.PageStatus
import app.awn.quran.feature.hifz.method.PageTableLoader
import app.awn.quran.feature.hifz.method.PartGrade
import app.awn.quran.feature.hifz.method.PartKind
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val WAIT_MILLIS = 10_000L
private const val POLL_MILLIS = 10L
private const val THIRTY_MINUTES_MILLIS = 30 * 60 * 1_000L
private const val TWO_HOURS_MILLIS = 2 * 60 * 60 * 1_000L

/**
 * The practice rules of the controller: a done part practised again records nothing, a revision
 * with no page reached is not saved, and idle time is not counted as practice.
 */
@RunWith(RobolectricTestRunner::class)
class HifzPracticeRulesTest {

    private var nowMillis = testDay.atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private lateinit var database: HifzDatabase
    private lateinit var repository: HifzRepository
    private lateinit var scope: CoroutineScope
    private lateinit var hifz: HifzController

    private val text =
        FakeQuranTextRepository(
            wordsByAyah =
                (1..4)
                    .associate { number ->
                        ayah(number) to listOf(Word(WordKey(2, number, 1), "كلمة", null, null))
                    }
                    .toMutableMap(),
            pageByAyah = (1..4).associate { ayah(it) to 1 }.toMutableMap(),
            totalPages = 1,
        )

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
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        hifz =
            HifzController(
                repository,
                PageTableLoader(text),
                flowOf(ScriptId.QpcHafs),
                scope,
            )
        scope.launch { hifz.screenState.collect {} }
    }

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    private fun readyState(): HifzState {
        awaitUntil { hifz.screenState.value is HifzScreenState.Ready }
        return (hifz.screenState.value as HifzScreenState.Ready).state
    }

    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + WAIT_MILLIS
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "The state did not settle in time." }
            Thread.sleep(POLL_MILLIS)
        }
    }

    private fun allFirm() = (1..4).associate { ayah(it) to AyahFirmness.Firm }

    @Test
    fun practisingADoneLessonAgainRecordsNothing() = runBlocking {
        repository.savePlan(planOf())
        readyState()
        hifz.startNextPart()
        hifz.saveLesson(allFirm())
        awaitUntil { readyState().assignment.newLesson?.isDone == true }

        val extra = hifz.startPractice(PartKind.NewLesson)
        hifz.saveLesson(allFirm())

        assertEquals(PracticeMode.ExtraPractice, extra?.mode)
        assertNull(hifz.practice.value)
        assertEquals(1, repository.observeFinishedOn(testDay).first().size)
    }

    @Test
    fun aRevisionWithNoPageReachedIsNotSavedAndPracticeStaysOpen() = runBlocking {
        repository.savePlan(planOf())
        readyState()
        hifz.markPages(1..1, PageStatus.Memorised)
        awaitUntil { readyState().records[1]?.status == PageStatus.Memorised }
        hifz.startPractice(PartKind.Old)

        val saved = hifz.saveRevision(emptyMap())

        assertFalse(saved)
        assertNotNull(hifz.practice.value)
    }

    @Test
    fun aPracticeLeftIdleCountsAtMostHalfAnHour() = runBlocking {
        repository.savePlan(planOf())
        readyState()
        hifz.markPages(1..1, PageStatus.Memorised)
        awaitUntil { readyState().records[1]?.status == PageStatus.Memorised }
        hifz.startPractice(PartKind.Old)

        nowMillis += TWO_HOURS_MILLIS
        assertTrue(hifz.saveRevision(mapOf(1 to PartGrade.Good)))

        awaitUntil { runBlocking { repository.observeJournalFrom(testDay).first() }.isNotEmpty() }
        val entry = repository.observeJournalFrom(testDay).first().single()
        assertEquals(THIRTY_MINUTES_MILLIS, entry.durationMillis)
    }

    @Test
    fun choosingAMethodKeepsThePlansPrint() = runBlocking {
        repository.savePlan(planOf().copy(printLayout = PageLayoutFamily.Madani1405))
        readyState()

        hifz.chooseMethod(HifzMethodId.FixedAyahs)

        awaitUntil { readyState().plan.method == HifzMethodId.FixedAyahs }
        assertEquals(PageLayoutFamily.Madani1405, readyState().plan.printLayout)
    }
}
