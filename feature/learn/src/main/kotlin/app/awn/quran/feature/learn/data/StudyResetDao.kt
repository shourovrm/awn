package app.awn.quran.feature.learn.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy

/** Deletes and puts back whole rows, for starting a part of the study again. */
@Dao
interface StudyResetDao {
    @Delete
    suspend fun deleteLessons(
        done: List<LessonDoneEntity>,
        unitProgress: List<UnitProgressEntity>,
        steps: List<LearnStepEntity>,
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(
        done: List<LessonDoneEntity>,
        unitProgress: List<UnitProgressEntity>,
        steps: List<LearnStepEntity>,
    )

    @Delete
    suspend fun deleteWords(
        cards: List<WordCardEntity>,
        queued: List<QueuedWordEntity>,
        grammarCards: List<GrammarCardEntity>,
        sets: List<LearnSetEntity>,
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWords(
        cards: List<WordCardEntity>,
        queued: List<QueuedWordEntity>,
        grammarCards: List<GrammarCardEntity>,
        sets: List<LearnSetEntity>,
    )

    @Delete suspend fun deleteAyahs(cards: List<CardEntity>, events: List<EventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAyahs(cards: List<CardEntity>, events: List<EventEntity>)
}
