package app.awn.quran.feature.learn.words

import app.awn.quran.core.data.fsrs.FsrsCard
import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.feature.learn.data.GrammarCardEntity
import app.awn.quran.feature.learn.data.WordCardEntity

/** What the word list says about a word. */
enum class WordStatus {
    /** The word has not been shown yet. */
    NotMet,

    /** Shown, but its next review is not yet far enough away to count as known. */
    Learning,

    /** Its next review is at least [WordProgress.KNOWN_INTERVAL_DAYS] days after the last one. */
    Known,
}

/**
 * The figures behind "words met", "words known" and "share of the Quran". Only the user's own
 * answers in sessions move a card, so a self-started quiz never changes these figures.
 */
object WordProgress {

    /**
     * A word is known when it is in the Review state and its next review falls this many days or
     * more after the last one. Words in the Learning or Relearning state are never known.
     */
    const val KNOWN_INTERVAL_DAYS = 21

    /** A word forgotten this many times is weak, unless it is known now. */
    const val WEAK_LAPSES = 3

    private const val MILLIS_PER_DAY = 86_400_000L

    fun statusOf(card: WordCardEntity?): WordStatus =
        when {
            card == null -> WordStatus.NotMet
            isKnown(card) -> WordStatus.Known
            else -> WordStatus.Learning
        }

    fun isKnown(card: WordCardEntity): Boolean {
        val lastReview = card.lastReview ?: return false
        val intervalMillis = card.due - lastReview
        return card.state == FsrsState.Review.value &&
            intervalMillis >= KNOWN_INTERVAL_DAYS * MILLIS_PER_DAY
    }

    /** A word forgotten [WEAK_LAPSES] times or more and not known now. */
    fun isWeak(card: WordCardEntity): Boolean = card.lapses >= WEAK_LAPSES && !isKnown(card)

    /** The share of all Quran words that the forms in [knownRanks] cover, from 0.0 to 1.0. */
    fun coverage(knownRanks: Collection<Int>, frequency: WordFrequency): Double {
        val covered = knownRanks.sumOf { frequency.occurrenceCount(it) }
        return covered.toDouble() / frequency.wordCount
    }

    /** The known forms' coverage after learning the [count] most frequent forms, for the chart. */
    fun coverageOfTopForms(count: Int, frequency: WordFrequency): Double =
        coverage((1..count.coerceAtMost(frequency.formCount)).toList(), frequency)
}

/** The FSRS card of a word, for the scheduler. */
fun WordCardEntity.toFsrsCard(): FsrsCard =
    FsrsCard(
        state = FsrsState.entries.first { it.value == state },
        step = step,
        stability = stability,
        difficulty = difficulty,
        dueMillis = due,
        lastReviewMillis = lastReview,
    )

/** The FSRS card of a grammar point, for the scheduler. */
fun GrammarCardEntity.toFsrsCard(): FsrsCard =
    FsrsCard(
        state = FsrsState.entries.first { it.value == state },
        step = step,
        stability = stability,
        difficulty = difficulty,
        dueMillis = due,
        lastReviewMillis = lastReview,
    )
