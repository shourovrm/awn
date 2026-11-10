package app.awn.quran.feature.learn

import android.content.Context
import app.awn.quran.core.data.MyWordMark
import app.awn.quran.core.data.RemovedMyWord
import app.awn.quran.core.data.WordKey
import app.awn.quran.feature.learn.course.CourseChoices
import app.awn.quran.feature.learn.course.PageWords
import app.awn.quran.feature.learn.session.Pace
import app.awn.quran.feature.learn.session.TodayQueue
import app.awn.quran.feature.learn.words.CourseSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** What the Today row on the Quran tab says about the word course. */
data class CourseTodayLine(val minutes: Int, val newWords: Int, val reviews: Int)

/**
 * The course's line for the Today row, or null when the course has not started or nothing is left
 * for today.
 */
internal fun courseTodayLine(
    queue: TodayQueue,
    pace: Pace,
    courseStarted: Boolean,
): CourseTodayLine? {
    if (!courseStarted || queue.isEmpty) return null
    return CourseTodayLine(
        minutes = queue.minutes(pace),
        newWords = queue.newWordCount,
        reviews = queue.reviewCount,
    )
}

/** Today's course line; it changes as the user finishes words. Null while there is none. */
fun learnCourseTodayLine(context: Context): Flow<CourseTodayLine?> {
    val services = LearnServices.get(context)
    return combine(
            services.courseRepository.observeSnapshot(),
            services.settings.courseStarted,
            services.settings.newWordsPerDay,
            services.settings.includeLetters,
        ) { snapshot, courseStarted, newWordsPerDay, includeLetters ->
            CourseTodayInputs(snapshot, courseStarted, newWordsPerDay, includeLetters)
        }
        .map { inputs ->
            if (!inputs.courseStarted) {
                null
            } else {
                val choices = CourseChoices(inputs.newWordsPerDay, inputs.includeLetters)
                val queue = services.queueToday(inputs.snapshot, choices)
                courseTodayLine(queue, services.courseRepository.pace(), inputs.courseStarted)
            }
        }
        .distinctUntilChanged()
}

private class CourseTodayInputs(
    val snapshot: CourseSnapshot,
    val courseStarted: Boolean,
    val newWordsPerDay: Int,
    val includeLetters: Boolean,
)

/** Whether the course already holds [word]'s form, met or queued; changes when the user adds it. */
fun learnWordIsAdded(context: Context, word: WordKey): Flow<Boolean> {
    val services = LearnServices.get(context)
    return flow {
        val rank = services.courseAssets().forms.rankOf(word)
        emitAll(
            services.courseRepository.observeSnapshot().map { snapshot ->
                rank in snapshot.wordCards || rank in snapshot.queuedRanks
            },
        )
    }
}

/**
 * How well the user knows the form of each of [words], again after every answer: the Quran page
 * marks known words and words being learned. A word not met yet has no entry.
 */
fun learnWordMarks(context: Context, words: Collection<WordKey>): Flow<Map<WordKey, MyWordMark>> {
    val services = LearnServices.get(context)
    return flow {
        val forms = services.courseAssets().forms
        emitAll(
            services.courseRepository
                .observeSnapshot()
                .map { snapshot -> PageWords.marks(words, forms, snapshot) }
                .distinctUntilChanged(),
        )
    }
}

/**
 * Takes the form of [word] out of the course, queue entry and card alike, and returns the handle
 * that puts the exact rows back. The rows are held in memory by the handle only.
 */
suspend fun learnRemoveWord(context: Context, word: WordKey): RemovedMyWord {
    val services = LearnServices.get(context)
    val repository = services.courseRepository
    val removed = repository.removeWord(services.courseAssets().forms.rankOf(word))
    return RemovedMyWord { repository.restoreWord(removed) }
}

/** Queues the form of [word] among the words taught next. */
suspend fun learnAddWord(context: Context, word: WordKey) {
    val services = LearnServices.get(context)
    services.courseRepository.queueWord(services.courseAssets().forms.rankOf(word))
}
