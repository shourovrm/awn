package app.awn.quran.feature.learn.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** Reads, deletes and puts back whole rows, for starting a part of the study again. */
// Three queries for each table that holds study.
@Suppress("TooManyFunctions")
@Dao
interface StudyResetDao {
    @Query("SELECT * FROM lesson_done") suspend fun lessonsDone(): List<LessonDoneEntity>

    @Delete suspend fun deleteLessonsDone(rows: List<LessonDoneEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessonsDone(rows: List<LessonDoneEntity>)

    @Query("SELECT * FROM unit_progress") suspend fun unitProgress(): List<UnitProgressEntity>

    @Delete suspend fun deleteUnitProgress(rows: List<UnitProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnitProgress(rows: List<UnitProgressEntity>)

    @Query("SELECT * FROM learn_step") suspend fun steps(): List<LearnStepEntity>

    @Delete suspend fun deleteSteps(rows: List<LearnStepEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(rows: List<LearnStepEntity>)

    @Query("SELECT * FROM word_card") suspend fun wordCards(): List<WordCardEntity>

    @Delete suspend fun deleteWordCards(rows: List<WordCardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWordCards(rows: List<WordCardEntity>)

    @Query("SELECT * FROM queued_word") suspend fun queuedWords(): List<QueuedWordEntity>

    @Delete suspend fun deleteQueuedWords(rows: List<QueuedWordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueuedWords(rows: List<QueuedWordEntity>)

    @Query("SELECT * FROM grammar_card") suspend fun grammarCards(): List<GrammarCardEntity>

    @Delete suspend fun deleteGrammarCards(rows: List<GrammarCardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrammarCards(rows: List<GrammarCardEntity>)

    @Query("SELECT * FROM learn_set") suspend fun sets(): List<LearnSetEntity>

    @Delete suspend fun deleteSets(rows: List<LearnSetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(rows: List<LearnSetEntity>)

    @Query("SELECT * FROM card") suspend fun ayahCards(): List<CardEntity>

    @Delete suspend fun deleteAyahCards(rows: List<CardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAyahCards(rows: List<CardEntity>)

    @Query("SELECT * FROM event") suspend fun events(): List<EventEntity>

    @Delete suspend fun deleteEvents(rows: List<EventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(rows: List<EventEntity>)
}
