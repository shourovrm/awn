package app.awn.quran.feature.learn.progress

import androidx.room.withTransaction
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
import app.awn.quran.feature.learn.data.UnitProgressEntity
import app.awn.quran.feature.learn.data.WordCardEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** A part of the user's study that can be started again. */
enum class StudySection {
    ReadArabic,
    WordsAndGrammar,
    Tajweed,
    Hifz,
    Everything;

    /** The single parts this one stands for. */
    val parts: List<StudySection>
        get() = if (this == Everything) entries - Everything else listOf(this)
}

/** Puts back what starting again deleted. */
fun interface UndoStudyReset {
    suspend fun undo()
}

/** The study the Hifz tab keeps. :app connects it, because Learn does not depend on Hifz. */
interface HifzStudy {
    /** How many pages the user knows. */
    fun knownPages(): Flow<Int>

    /** Forgets the pages, the saved parts and the mistakes. */
    suspend fun clear(): UndoStudyReset
}

/** The sections that have anything in learn.db, and the ayahs that are up for revision. */
data class StoredStudy(val sections: Set<StudySection>, val revisionAyahs: Int)

/** Starts a part of the study again by deleting its rows, and keeps them until the undo ends. */
class StudyReset(private val database: LearnDatabase, private val settings: LearnSettings) {

    private val dao = database.studyResetDao()

    suspend fun stored(): StoredStudy =
        database.withTransaction {
            val rows = StudySection.Everything.parts.associateWith { rowsOf(it) }
            StoredStudy(
                sections = rows.filterValues { it.hasStudy }.keys,
                revisionAyahs = rows.getValue(StudySection.Hifz).ayahCards.size,
            )
        }

    /** Deletes what [section] holds, here and, for Hifz, through [hifz]. */
    suspend fun clear(section: StudySection, hifz: HifzStudy?): UndoStudyReset {
        val parts = section.parts
        val deleted =
            database.withTransaction { parts.map { part -> rowsOf(part).also { delete(it) } } }
        val celebratedLevels =
            if (StudySection.WordsAndGrammar in parts) settings.celebratedLevels.first() else null
        if (celebratedLevels != null) settings.setCelebratedLevels(emptySet())
        val undoHifz = if (StudySection.Hifz in parts) hifz?.clear() else null
        return UndoStudyReset {
            database.withTransaction { deleted.forEach { restore(it) } }
            celebratedLevels?.let { settings.setCelebratedLevels(it) }
            undoHifz?.undo()
        }
    }

    private suspend fun rowsOf(section: StudySection): StudyRows =
        when (section) {
            StudySection.ReadArabic -> lessonRows { it.startsWith(LETTERS_PREFIX) }
            StudySection.WordsAndGrammar -> wordsAndGrammarRows()
            // Every other lesson is Tajweed, the older ids without a prefix included.
            StudySection.Tajweed -> lessonRows { !it.startsWith(LETTERS_PREFIX) && !isGrammar(it) }
            StudySection.Hifz ->
                StudyRows(
                    ayahCards = dao.ayahCards(),
                    events = dao.events().filter { it.kind in HIFZ_EVENT_KINDS },
                )
            StudySection.Everything -> error("Everything is cleared one part at a time.")
        }

    private suspend fun lessonRows(isOfSection: (String) -> Boolean): StudyRows =
        StudyRows(
            lessonsDone = dao.lessonsDone().filter { isOfSection(it.lessonId) },
            unitProgress = dao.unitProgress().filter { isOfSection(it.lessonId) },
            steps =
                dao.steps().filter { it.itemKind == StepItemKind.LESSON && isOfSection(it.item) },
        )

    private suspend fun wordsAndGrammarRows(): StudyRows {
        val lessons = lessonRows(::isGrammar)
        val wordSteps = dao.steps().filter { it.itemKind == StepItemKind.WORD }
        return lessons.copy(
            steps = lessons.steps + wordSteps,
            wordCards = dao.wordCards(),
            queuedWords = dao.queuedWords(),
            grammarCards = dao.grammarCards(),
            sets = dao.sets(),
        )
    }

    private fun isGrammar(lessonId: String): Boolean =
        GRAMMAR_PREFIXES.any { lessonId.startsWith(it) }

    private suspend fun delete(rows: StudyRows) {
        dao.deleteLessonsDone(rows.lessonsDone)
        dao.deleteUnitProgress(rows.unitProgress)
        dao.deleteSteps(rows.steps)
        dao.deleteWordCards(rows.wordCards)
        dao.deleteQueuedWords(rows.queuedWords)
        dao.deleteGrammarCards(rows.grammarCards)
        dao.deleteSets(rows.sets)
        dao.deleteAyahCards(rows.ayahCards)
        dao.deleteEvents(rows.events)
    }

    private suspend fun restore(rows: StudyRows) {
        dao.insertLessonsDone(rows.lessonsDone)
        dao.insertUnitProgress(rows.unitProgress)
        dao.insertSteps(rows.steps)
        dao.insertWordCards(rows.wordCards)
        dao.insertQueuedWords(rows.queuedWords)
        dao.insertGrammarCards(rows.grammarCards)
        dao.insertSets(rows.sets)
        dao.insertAyahCards(rows.ayahCards)
        dao.insertEvents(rows.events)
    }

    private companion object {
        const val LETTERS_PREFIX = "letters-"
        val GRAMMAR_PREFIXES = listOf("grammar-", "basics-")

        /** Page opens stay: they are the reading history. */
        val HIFZ_EVENT_KINDS =
            setOf(
                EventKind.AYAH_GREEN,
                EventKind.HIFZ_CLEAN,
                EventKind.HIFZ_WITH_SKIPS,
                EventKind.REVISION_RATED,
            )
    }
}

/** The rows of learn.db that one section owns. */
private data class StudyRows(
    val lessonsDone: List<LessonDoneEntity> = emptyList(),
    val unitProgress: List<UnitProgressEntity> = emptyList(),
    val steps: List<LearnStepEntity> = emptyList(),
    val wordCards: List<WordCardEntity> = emptyList(),
    val queuedWords: List<QueuedWordEntity> = emptyList(),
    val grammarCards: List<GrammarCardEntity> = emptyList(),
    val sets: List<LearnSetEntity> = emptyList(),
    val ayahCards: List<CardEntity> = emptyList(),
    val events: List<EventEntity> = emptyList(),
) {
    /** True when the user would lose something; events alone show nowhere. */
    val hasStudy: Boolean
        get() =
            listOf(
                    lessonsDone,
                    unitProgress,
                    steps,
                    wordCards,
                    queuedWords,
                    grammarCards,
                    sets,
                    ayahCards,
                )
                .any { it.isNotEmpty() }
}
