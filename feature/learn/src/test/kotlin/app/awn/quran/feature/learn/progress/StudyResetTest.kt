package app.awn.quran.feature.learn.progress

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.feature.learn.data.CardEntity
import app.awn.quran.feature.learn.data.EventEntity
import app.awn.quran.feature.learn.data.EventKind
import app.awn.quran.feature.learn.data.GrammarCardEntity
import app.awn.quran.feature.learn.data.LearnDatabase
import app.awn.quran.feature.learn.data.LearnSetEntity
import app.awn.quran.feature.learn.data.LearnStepEntity
import app.awn.quran.feature.learn.data.LessonDoneEntity
import app.awn.quran.feature.learn.data.QueuedWordEntity
import app.awn.quran.feature.learn.data.StepItemKind
import app.awn.quran.feature.learn.data.StepOutcome
import app.awn.quran.feature.learn.data.UnitProgressEntity
import app.awn.quran.feature.learn.data.WordCardEntity
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Starting a part of the study again deletes its rows only, and undo puts the same rows back. */
@RunWith(RobolectricTestRunner::class)
class StudyResetTest {

    private lateinit var database: LearnDatabase
    private lateinit var settingsScope: CoroutineScope
    private lateinit var settings: LearnSettings
    private lateinit var reset: StudyReset

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room.inMemoryDatabaseBuilder(context, LearnDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        settingsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val file = File.createTempFile("learn_settings", ".preferences_pb").also { it.delete() }
        settings = LearnSettings(PreferenceDataStoreFactory.create(scope = settingsScope) { file })
        reset = StudyReset(database, settings)
        runBlocking { seed() }
    }

    @After
    fun tearDown() {
        runBlocking { settingsScope.coroutineContext.job.cancelAndJoin() }
        database.close()
    }

    private suspend fun seed() {
        val words = database.wordDao()
        LESSON_IDS.forEach { id ->
            words.markLessonDone(LessonDoneEntity(id, doneAt = 1))
            database.unitProgressDao().upsert(UnitProgressEntity(id, 1, 2, updatedAt = 1))
            words.insertStep(step(StepItemKind.LESSON, id))
        }
        words.insertStep(step(StepItemKind.WORD, "77"))
        words.upsertWordCard(
            WordCardEntity(77, 2.0, 5.0, 10, 1, 1, 0, state = 2, step = 0, metAt = 1, null),
        )
        words.queueWord(QueuedWordEntity(88, addedAt = 1))
        words.upsertGrammarCard(GrammarCardEntity("grammar-01", 2.0, 5.0, 10, 1, 1, 0, 2, 0))
        words.upsertSet(LearnSetEntity(1, startedAt = 1, finishedAt = null))
        database.dao().upsertCard(CardEntity(1, 1, 2.0, 5.0, 10, 1, 1, 0, state = 2))
        EVENT_KINDS.forEach { kind ->
            val event = EventEntity(kind = kind, surah = 1, ayah = 1, page = 1, at = 1)
            database.dao().insertEvent(event)
        }
        settings.markLevelCelebrated(1)
    }

    private fun step(itemKind: String, item: String) =
        LearnStepEntity(
            at = 1,
            kind = "lesson",
            itemKind = itemKind,
            item = item,
            questionType = null,
            outcome = StepOutcome.SEEN,
            millis = 1,
            isOwnQuiz = false,
        )

    /** Every row of the tables a reset may touch, so two states can be compared. */
    private suspend fun rows(): Map<String, Set<Any>> {
        val dao = database.studyRowsDao()
        return mapOf(
            "lessonsDone" to dao.lessonsDone().toSet(),
            "unitProgress" to dao.unitProgress().toSet(),
            "steps" to dao.steps().toSet(),
            "wordCards" to dao.wordCards().toSet(),
            "queuedWords" to dao.queuedWords().toSet(),
            "grammarCards" to dao.grammarCards().toSet(),
            "sets" to dao.sets().toSet(),
            "ayahCards" to dao.ayahCards().toSet(),
            "events" to dao.events().toSet(),
        )
    }

    private suspend fun doneLessons() =
        database.studyRowsDao().lessonsDone().map { it.lessonId }.toSet()

    private suspend fun progressLessons() =
        database.studyRowsDao().unitProgress().map { it.lessonId }.toSet()

    private suspend fun lessonSteps() =
        database
            .studyRowsDao()
            .steps()
            .filter { it.itemKind == StepItemKind.LESSON }
            .map { it.item }
            .toSet()

    private suspend fun assertLessonsLeft(expected: Set<String>) {
        assertEquals(expected, doneLessons())
        assertEquals(expected, progressLessons())
        assertEquals(expected, lessonSteps())
    }

    @Test
    fun readArabicDeletesOnlyTheLettersLessons() = runBlocking {
        val before = rows()

        reset.clear(StudySection.ReadArabic, hifz = null)

        assertLessonsLeft(LESSON_IDS.toSet() - "letters-01")
        val after = rows()
        listOf("wordCards", "queuedWords", "grammarCards", "sets", "ayahCards", "events").forEach {
            assertEquals(it, before[it], after[it])
        }
    }

    @Test
    fun wordsAndGrammarDeletesTheWordTablesAndGrammarLessons() = runBlocking {
        val before = rows()

        reset.clear(StudySection.WordsAndGrammar, hifz = null)

        assertLessonsLeft(setOf("letters-01", "tajweed-12", "makharij"))
        val after = rows()
        listOf("wordCards", "queuedWords", "grammarCards", "sets").forEach {
            assertEquals(it, emptySet<Any>(), after[it])
        }
        assertTrue(database.studyRowsDao().steps().none { it.itemKind == StepItemKind.WORD })
        assertEquals(before["ayahCards"], after["ayahCards"])
        assertEquals(before["events"], after["events"])
        assertEquals(emptySet<Int>(), settings.celebratedLevels.first())
    }

    @Test
    fun tajweedDeletesItsLessonsAndTheOlderIdsWithoutAPrefix() = runBlocking {
        val before = rows()

        reset.clear(StudySection.Tajweed, hifz = null)

        assertLessonsLeft(setOf("letters-01", "grammar-01", "basics-03"))
        assertEquals(before["wordCards"], rows()["wordCards"])
        assertEquals(setOf(1), settings.celebratedLevels.first())
    }

    @Test
    fun clearingLessonsDeletesOnlyThemAndUndoPutsThemBack() = runBlocking {
        val before = rows()

        val undo = reset.clearLessons(setOf("letters-01", "grammar-01"))

        assertLessonsLeft(LESSON_IDS.toSet() - "letters-01" - "grammar-01")
        assertEquals(before["wordCards"], rows()["wordCards"])

        undo.undo()

        assertEquals(before, rows())
    }

    @Test
    fun hifzDeletesTheAyahCardsAndRecitingButKeepsThePagesOpened() = runBlocking {
        val before = rows()
        val hifz = FakeHifzStudy()

        reset.clear(StudySection.Hifz, hifz)

        val after = rows()
        assertEquals(emptySet<Any>(), after["ayahCards"])
        assertEquals(
            listOf(EventKind.PAGE_OPENED),
            database.studyRowsDao().events().map { it.kind },
        )
        listOf("lessonsDone", "unitProgress", "steps", "wordCards").forEach {
            assertEquals(it, before[it], after[it])
        }
        assertEquals(1, hifz.clears)
    }

    @Test
    fun everythingClearsAllFourAndUndoRestoresTheSameRows() = runBlocking {
        val before = rows()
        val hifz = FakeHifzStudy()

        val undo = reset.clear(StudySection.Everything, hifz)

        assertLessonsLeft(emptySet())
        listOf("steps", "wordCards", "queuedWords", "grammarCards", "sets", "ayahCards").forEach {
            assertEquals(it, emptySet<Any>(), rows()[it])
        }
        assertEquals(emptySet<StudySection>(), reset.stored().sections)

        undo.undo()

        assertEquals(before, rows())
        assertEquals(setOf(1), settings.celebratedLevels.first())
        assertEquals(1, hifz.undos)
    }

    @Test
    fun undoOfOneSectionRestoresExactlyItsRows() = runBlocking {
        val before = rows()

        reset.clear(StudySection.WordsAndGrammar, hifz = null).undo()

        assertEquals(before, rows())
    }

    @Test
    fun storedNamesTheSectionsThatHaveSomething() = runBlocking {
        assertEquals(StudySection.Everything.parts.toSet(), reset.stored().sections)
        assertEquals(1, reset.stored().revisionAyahs)

        reset.clear(StudySection.Tajweed, hifz = null)

        assertEquals(
            StudySection.Everything.parts.toSet() - StudySection.Tajweed,
            reset.stored().sections,
        )
    }

    private class FakeHifzStudy : HifzStudy {
        var clears = 0
        var undos = 0

        override fun knownPages(): Flow<Int> = flowOf(0)

        override suspend fun clear(): UndoStudyReset {
            clears++
            return UndoStudyReset { undos++ }
        }
    }

    private companion object {
        val LESSON_IDS = listOf("letters-01", "grammar-01", "basics-03", "tajweed-12", "makharij")
        val EVENT_KINDS =
            listOf(
                EventKind.PAGE_OPENED,
                EventKind.AYAH_GREEN,
                EventKind.HIFZ_CLEAN,
                EventKind.HIFZ_WITH_SKIPS,
                EventKind.REVISION_RATED,
            )
    }
}
