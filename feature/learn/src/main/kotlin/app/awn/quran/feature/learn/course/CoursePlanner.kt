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

    /** The start lessons not done, in order: letters first when chosen, then basics. */
    fun startLessons(snapshot: CourseSnapshot, choices: CourseChoices): List<CourseLesson> {
        val letters =
            if (choices.includeLetters) content.inCourse(LessonCourse.Letters) else emptyList()
        return (letters + content.inCourse(LessonCourse.Basics)).filter {
            it.id !in snapshot.doneLessonIds
        }
    }

    private fun hasFinishedStartLesson(snapshot: CourseSnapshot, choices: CourseChoices): Boolean {
        val all =
            content.inCourse(LessonCourse.Basics) +
                if (choices.includeLetters) content.inCourse(LessonCourse.Letters) else emptyList()
        return all.any { it.id in snapshot.doneLessonIds }
    }

    private fun grammarLessons(snapshot: CourseSnapshot): List<CourseLesson> =
        content.inCourse(LessonCourse.Grammar).filter { it.id !in snapshot.doneLessonIds }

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
        val grammar =
            snapshot.grammarCards.values.map {
                QueueItem.Ask(ItemRef.Grammar(it.lessonId), it.due, it.state != reviewState)
            }
        return (words + grammar).sortedBy { it.dueMillis }
    }

    private fun reviewCap(choices: CourseChoices): Int =
        choices.newWordsPerDay * REVIEWS_PER_NEW_WORD

    /**
     * How many new words today may still add. None when today's reviews already pass the cap, and
     * none before a start lesson is finished.
     */
    private fun newWordAllowance(
        snapshot: CourseSnapshot,
        counts: TodayCounts,
        choices: CourseChoices,
        extraNewWords: Int,
        dueReviewCount: Int,
    ): Int {
        val reviewsPassTheCap = dueReviewCount + counts.reviewsDone > reviewCap(choices)
        val startLessonWaiting = startLessons(snapshot, choices).isNotEmpty()
        val wordsHaveNotBegun = startLessonWaiting && !hasFinishedStartLesson(snapshot, choices)
        if (reviewsPassTheCap || wordsHaveNotBegun) return 0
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
     * The one lesson of today, or null when one was done today. A start lesson comes first; then
     * the first grammar lesson whose words the user has met.
     */
    private fun lessonId(
        snapshot: CourseSnapshot,
        counts: TodayCounts,
        choices: CourseChoices,
    ): String? {
        if (counts.lessonsDone > 0) return null
        val metRanks = snapshot.wordCards.keys
        val waitingGrammar =
            grammarLessons(snapshot).firstOrNull { lesson ->
                lesson.introducedBy.any { frequency.rankOf(it) in metRanks }
            }
        return startLessons(snapshot, choices).firstOrNull()?.id ?: waitingGrammar?.id
    }

    companion object {
        /** Reviews a day may hold for each new word the user chose: ten reviews for ten words. */
        const val REVIEWS_PER_NEW_WORD = 10

        private const val NEW_WORD_CANDIDATES = 40
    }
}
