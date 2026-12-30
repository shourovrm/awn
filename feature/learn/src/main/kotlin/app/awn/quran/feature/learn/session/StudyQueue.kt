package app.awn.quran.feature.learn.session

import kotlin.math.ceil
import kotlin.math.max

/** A thing the user revises: one word, or one grammar point (a lesson that has a check). */
sealed interface ItemRef {
    data class Word(val rank: Int) : ItemRef

    data class Grammar(val lessonId: String) : ItemRef
}

/** One thing a sitting can show next. */
sealed interface QueueItem {
    /** A lesson to read, with its check when it has one. */
    data class Lesson(val lessonId: String) : QueueItem

    /** A word shown for the first time. */
    data class NewWord(val rank: Int) : QueueItem

    /**
     * A word or grammar point to answer. [isRepeating] is true while it repeats within minutes (new
     * today or just forgotten) and false for a review that was due by date.
     */
    data class Ask(val item: ItemRef, val dueMillis: Long, val isRepeating: Boolean) : QueueItem
}

/** Everything left to do today, worked out from the database at one moment. */
data class TodayQueue(
    /** The next grammar rule of today, shown after the new words; null when none is waiting. */
    val lessonId: String?,
    /** Items repeating within minutes, earliest due first. */
    val repeating: List<QueueItem.Ask>,
    /** Reviews due by date, oldest first, already cut to what today still allows. */
    val reviews: List<QueueItem.Ask>,
    /** New words in teaching order, already cut to what today still allows. */
    val newWords: List<Int>,
) {
    val reviewCount: Int
        get() = repeating.size + reviews.size

    val newWordCount: Int
        get() = newWords.size

    val lessonIds: List<String>
        get() = listOfNotNull(lessonId)

    val isEmpty: Boolean
        get() = lessonId == null && reviewCount == 0 && newWords.isEmpty()

    /** Screens still to come; a lesson counts as one screen, a new word as three. */
    val remaining: Int
        get() = lessonIds.size + reviewCount + newWordCount * SCREENS_PER_NEW_WORD

    /** Estimated minutes for what is left, from the user's [pace]; at least 1 unless empty. */
    fun minutes(pace: Pace): Int {
        if (isEmpty) return 0
        val seconds =
            lessonIds.size * pace.secondsPerLesson +
                reviewCount * pace.secondsPerReview +
                newWordCount * pace.secondsPerNewWord
        return max(1, ceil(seconds / SECONDS_PER_MINUTE).toInt())
    }

    companion object {
        val Empty = TodayQueue(null, emptyList(), emptyList(), emptyList())
    }
}

object StudyQueue {
    /** A new word is shown after this many reviews, so new words are spread through the reviews. */
    const val REVIEWS_BETWEEN_NEW_WORDS = 3

    /**
     * The next item of [queue], or null when today is finished. In order: a repeating item whose
     * time has come, earliest first, but not [justAnswered] while anything else is left; a new word
     * when there are no reviews left or enough reviews have passed; the grammar rule once no new
     * word is left, because it explains words just met; the oldest review; and last the earliest
     * repeating item even though its time has not come, so a sitting always ends with nothing left
     * for the same day.
     */
    fun next(
        queue: TodayQueue,
        nowMillis: Long,
        reviewsSinceNewWord: Int,
        justAnswered: ItemRef?,
    ): QueueItem? {
        val lessonId = queue.lessonId
        val otherRepeating = queue.repeating.filter { it.item != justAnswered }
        val repeatingDue = otherRepeating.firstOrNull { it.dueMillis <= nowMillis }
        return when {
            repeatingDue != null -> repeatingDue
            isNewWordNext(queue, reviewsSinceNewWord) -> QueueItem.NewWord(queue.newWords.first())
            lessonId != null && queue.newWords.isEmpty() -> QueueItem.Lesson(lessonId)
            queue.reviews.isNotEmpty() -> queue.reviews.first()
            else -> otherRepeating.firstOrNull() ?: queue.repeating.firstOrNull()
        }
    }

    private fun isNewWordNext(queue: TodayQueue, reviewsSinceNewWord: Int): Boolean =
        queue.newWords.isNotEmpty() &&
            (queue.reviews.isEmpty() || reviewsSinceNewWord >= REVIEWS_BETWEEN_NEW_WORDS)
}

private const val SCREENS_PER_NEW_WORD = 3
private const val SECONDS_PER_MINUTE = 60.0
