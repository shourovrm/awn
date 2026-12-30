package app.awn.quran.feature.learn.course

import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.core.data.fsrs.StudyDay
import app.awn.quran.feature.learn.session.ItemRef
import app.awn.quran.feature.learn.session.QueueItem
import app.awn.quran.feature.learn.session.TodayQueue
import app.awn.quran.feature.learn.words.CourseSnapshot
import app.awn.quran.feature.learn.words.LearnSets
import app.awn.quran.feature.learn.words.WordFrequency
import java.time.Instant
import java.time.ZonedDateTime
import kotlin.math.max

/** The user's choices that shape a day. */
data class CourseChoices(
    val newWordsPerDay: Int,
    val includeLetters: Boolean,
    val goal: StudyGoal = StudyGoal.Meaning,
)

/** What a user who reads already wants first; it decides what the home page starts with. */
enum class StudyGoal {
    Meaning,
    Tajweed,
}

/** What the database says about today, beside the cards themselves. */
data class TodayCounts(val newWordsMet: Int, val reviewsDone: Int, val lessonsDone: Int)

/**
 * What the sitting in progress changes about today. [extraNewWords] is added to the day's new-word
 * allowance when the user asks for more after finishing. [unavailable] are items that cannot be
 * shown on this phone now (a word whose meaning is not installed); they are left out, so the next
 * ones take their place.
 */
data class SittingChanges(
    val extraNewWords: Int = 0,
    val unavailable: Set<ItemRef> = emptySet(),
)

/**
 * Connects what the user has done ([CourseSnapshot]) to today's queue: which items repeat, which
 * reviews are due, which new words may still come and which lesson is waiting.
 */
class CoursePlanner(private val content: CourseContent, private val frequency: WordFrequency) {

    /** Today's queue at [now]; [sitting] holds what the sitting in progress changes. */
    fun queue(
        snapshot: CourseSnapshot,
        counts: TodayCounts,
        choices: CourseChoices,
        now: ZonedDateTime,
        sitting: SittingChanges = SittingChanges(),
    ): TodayQueue {
        val zone = now.zone
        val today = StudyDay.of(now.toInstant(), zone)
        val cards = cardAsks(snapshot).filter { it.item !in sitting.unavailable }
        val dueReviews = cards.filter {
            val dueDay = StudyDay.of(Instant.ofEpochMilli(it.dueMillis), zone)
            !it.isRepeating && !dueDay.isAfter(today)
        }
        val allowance =
            newWordAllowance(snapshot, counts, choices, sitting.extraNewWords, dueReviews.size)
        val newWords = availableNewWords(snapshot, allowance, sitting.unavailable)
        return TodayQueue(
            lessonId = lessonId(snapshot, counts, choices, newWords.size),
            repeating = cards.filter { it.isRepeating },
            reviews = dueReviews.take(max(0, reviewCap(choices) - counts.reviewsDone)),
            newWords = newWords,
        )
    }

    /**
     * Words and grammar wait until the user can sound out a word, when the user chose the letters.
     * Someone who has already met a word goes on with them.
     */
    private fun wordsWaitForReading(snapshot: CourseSnapshot, choices: CourseChoices): Boolean {
        if (!choices.includeLetters || snapshot.wordCards.isNotEmpty()) return false
        val part = LearnTracks.WORDS_OPEN_AFTER_READING_PART
        return !LearnTracks.isReadDownTo(part, content, snapshot.doneLessonIds)
    }

    /**
     * The first grammar rule not done, when the user will have met its sets of words by the end of
     * today. Its predecessor is done, since it is the first not done.
     */
    private fun waitingGrammarLesson(snapshot: CourseSnapshot, newWordCount: Int): CourseLesson? {
        val next =
            content.inCourse(LessonCourse.Grammar).firstOrNull { it.id !in snapshot.doneLessonIds }
                ?: return null
        val wordsNeeded = (next.afterSet ?: 0) * LearnSets.SET_SIZE
        return if (snapshot.wordsMet + newWordCount >= wordsNeeded) next else null
    }

    /** Words the user added first, then the most frequent words not yet met. */
    fun newWordRanks(snapshot: CourseSnapshot, limit: Int = NEW_WORD_CANDIDATES): List<Int> {
        val queued = snapshot.queuedRanks.filter { it !in snapshot.wordCards }
        val following =
            generateSequence(1) { it + 1 }
                .takeWhile { it <= frequency.formCount }
                .filter { it !in snapshot.wordCards && it !in queued }
        return (queued.asSequence() + following).take(limit).toList()
    }

    /**
     * Every word and grammar card as a question, earliest due first. A card not in the Review state
     * is answered again within the sitting, so it is repeating.
     */
    private fun cardAsks(snapshot: CourseSnapshot): List<QueueItem.Ask> {
        val reviewState = FsrsState.Review.value
        val words =
            snapshot.wordCards.values.map {
                QueueItem.Ask(ItemRef.Word(it.rank), it.due, it.state != reviewState)
            }
        // A card of a lesson the content no longer holds (an archived one) is not asked.
        val grammar =
            snapshot.grammarCards.values
                .filter { content.lesson(it.lessonId)?.course == LessonCourse.Grammar }
                .map {
                    QueueItem.Ask(ItemRef.Grammar(it.lessonId), it.due, it.state != reviewState)
                }
        return (words + grammar).sortedBy { it.dueMillis }
    }

    private fun reviewCap(choices: CourseChoices): Int =
        choices.newWordsPerDay * REVIEWS_PER_NEW_WORD

    /**
     * How many new words today may still add. None when today's reviews already pass the cap, and
     * none while words wait for Reading.
     */
    private fun newWordAllowance(
        snapshot: CourseSnapshot,
        counts: TodayCounts,
        choices: CourseChoices,
        extraNewWords: Int,
        dueReviewCount: Int,
    ): Int {
        val reviewsPassTheCap = dueReviewCount + counts.reviewsDone > reviewCap(choices)
        if (reviewsPassTheCap || wordsWaitForReading(snapshot, choices)) return 0
        return max(0, choices.newWordsPerDay + extraNewWords - counts.newWordsMet)
    }

    /** The first [allowance] unmet words in teaching order that are not [unavailable]. */
    private fun availableNewWords(
        snapshot: CourseSnapshot,
        allowance: Int,
        unavailable: Set<ItemRef>,
    ): List<Int> =
        newWordRanks(snapshot, allowance + unavailable.size)
            .filter { ItemRef.Word(it) !in unavailable }
            .take(allowance)

    /**
     * The next grammar rule of today, or null when today's rules are done: one for every set of new
     * words the user chose, and at least one. Reading lessons are not part of the queue: the home
     * page offers the next one by itself.
     */
    private fun lessonId(
        snapshot: CourseSnapshot,
        counts: TodayCounts,
        choices: CourseChoices,
        newWordCount: Int,
    ): String? {
        val rulesPerDay = max(1, choices.newWordsPerDay / LearnSets.SET_SIZE)
        if (counts.lessonsDone >= rulesPerDay || wordsWaitForReading(snapshot, choices)) return null
        return waitingGrammarLesson(snapshot, newWordCount)?.id
    }

    companion object {
        /** Reviews a day may hold for each new word the user chose: ten reviews for ten words. */
        const val REVIEWS_PER_NEW_WORD = 10

        private const val NEW_WORD_CANDIDATES = 40
    }
}
