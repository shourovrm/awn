package app.awn.quran.feature.learn.data

import androidx.room.Dao
import androidx.room.Query

/** Reads whole tables of the user's study. */
@Dao
interface StudyRowsDao {
    @Query("SELECT * FROM lesson_done") suspend fun lessonsDone(): List<LessonDoneEntity>

    @Query("SELECT * FROM unit_progress") suspend fun unitProgress(): List<UnitProgressEntity>

    @Query("SELECT * FROM learn_step") suspend fun steps(): List<LearnStepEntity>

    @Query("SELECT * FROM word_card") suspend fun wordCards(): List<WordCardEntity>

    @Query("SELECT * FROM queued_word") suspend fun queuedWords(): List<QueuedWordEntity>

    @Query("SELECT * FROM grammar_card") suspend fun grammarCards(): List<GrammarCardEntity>

    @Query("SELECT * FROM learn_set") suspend fun sets(): List<LearnSetEntity>

    @Query("SELECT * FROM card") suspend fun ayahCards(): List<CardEntity>

    @Query("SELECT * FROM event") suspend fun events(): List<EventEntity>
}
