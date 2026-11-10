package app.awn.quran.feature.learn.course

import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.core.data.fsrs.StudyDay
import app.awn.quran.feature.learn.session.ItemRef
import app.awn.quran.feature.learn.session.QueueItem
import app.awn.quran.feature.learn.session.TodayQueue
import app.awn.quran.feature.learn.words.CourseSnapshot
import app.awn.quran.feature.learn.words.WordFrequency
import java.time.Instant
import java.time.ZonedDateTime
import kotlin.math.max

/** The user's choices that shape a day. */
data class CourseChoices(val newWordsPerDay: Int, val includeLetters: Boolean)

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
        return TodayQueue(
            lessonId = lessonId(snapshot, counts, choices),
            repeating = cards.filter { it.isRepeating },
            reviews = dueReviews.take(max(0, reviewCap(choices) - counts.reviewsDone)),
            newWords = availableNewWords(snapshot, allowance, sitting.unavailable),
        )
    }

    /** The Reading units not done, in order; none unless the user chose the letters. */
    private fun readingUnitsLeft(
        snapshot: CourseSnapshot,
        choices: CourseChoices,
    ): List<CourseLesson> =
        if (choices.includeLetters) {
            content.inCourse(LessonCourse.Letters).filter { it.id !in snapshot.doneLessonIds }
        } else {
            emptyList()
        }

    /** New words wait until one Reading unit is done, when the user chose the letters. */
    private fun wordsWaitForReading(snapshot: CourseSnapshot, choices: CourseChoices): Boolean {
        if (!choices.includeLetters) return false
        val units = content.inCourse(LessonCourse.Letters)
        return units.isNotEmpty() && units.none { it.id in snapshot.doneLessonIds }
    }

    /**
     * The first grammar lesson not done, when it is waiting: lesson 1 at once, any other lesson
     * once the reader has met a word that brings it. Its predecessor is done, since it is the first
     * not done.
     */
    private fun waitingGrammarLesson(snapshot: CourseSnapshot): CourseLesson? {
        val lessons = content.inCourse(LessonCourse.Grammar)
        val next = lessons.firstOrNull { it.id !in snapshot.doneLessonIds } ?: return null
        val metRanks = snapshot.wordCards.keys
        val isFirst = next.id == lessons.first().id
        val broughtByMetWord = next.introducedBy.any { frequency.rankOf(it) in metRanks }
        return if (isFirst || broughtByMetWord) next else null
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
     * none before a Reading unit is done when the user chose the letters.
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
     * The one lesson of today, or null when one was done today. A Reading unit comes first when the
     * user chose the letters; then the next grammar lesson, when it is waiting.
     */
    private fun lessonId(
        snapshot: CourseSnapshot,
        counts: TodayCounts,
        choices: CourseChoices,
    ): String? {
        if (counts.lessonsDone > 0) return null
        val readingUnit = readingUnitsLeft(snapshot, choices).firstOrNull()
        return readingUnit?.id ?: waitingGrammarLesson(snapshot)?.id
    }

    companion object {
        /** Reviews a day may hold for each new word the user chose: ten reviews for ten words. */
        const val REVIEWS_PER_NEW_WORD = 10

        private const val NEW_WORD_CANDIDATES = 40
    }
}
