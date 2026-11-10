package app.awn.quran.feature.learn.session

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.feature.learn.course.CourseLesson
import app.awn.quran.feature.learn.course.LessonScreenData

/** What the line above the progress bar says. The screens turn each into text. */
sealed interface FrameLabel {
    data object None : FrameLabel

    data class NewWord(val number: Int, val total: Int) : FrameLabel

    data class LessonScreen(val number: Int, val total: Int) : FrameLabel
}

/** One screen of a session. */
sealed interface SessionFrame {
    val label: FrameLabel

    /** A word met for the first time, with the ayahs where it appears. */
    data class NewWord(
        val info: WordInfo,
        val ayahs: List<AyahRef>,
        override val label: FrameLabel,
        /** The places of the word inside [ayahs], marked in the ayah cards. */
        val occurrences: List<WordKey> = emptyList(),
        /**
         * Up to three words of the same root that the user knows or is learning; empty hides the
         * card.
         */
        val sameRootWords: List<WordKey> = emptyList(),
    ) : SessionFrame

    /** One reading screen of a lesson. */
    data class Reading(
        val lesson: CourseLesson,
        val screen: LessonScreenData,
        override val label: FrameLabel,
    ) : SessionFrame

    /**
     * A question. [confirmWithButton] is true for the check at the end of a lesson, where the user
     * picks an option and then presses Check; elsewhere an option answers at once.
     */
    data class Ask(
        val question: Question,
        val confirmWithButton: Boolean,
        override val label: FrameLabel,
    ) : SessionFrame

    /**
     * The screen after an answer. [chosenIndex] is null when the user pressed "I don't know".
     * [ratingChoices] is set only for a right answer in today's work: the grades the user may tap.
     * [returnsSoon] is true when a wrong answer was saved as forgotten and returns within minutes.
     */
    data class Answer(
        val question: Question,
        val chosenIndex: Int?,
        val ratingChoices: RatingChoices?,
        val returnsSoon: Boolean,
        override val label: FrameLabel,
    ) : SessionFrame {
        val isCorrect: Boolean
            get() = chosenIndex == question.correctIndex
    }

    /** The end. */
    data class Finished(val summary: SessionSummary) : SessionFrame {
        override val label: FrameLabel = FrameLabel.None
    }
}

/** What the session did, for the end screen. */
data class SessionSummary(
    val isOwnQuiz: Boolean,
    /** Answers about words and points that were due by date, not repeating within minutes. */
    val wordsRevised: Int,
    val newWords: Int,
    /** Answers saved as forgotten in this sitting. */
    val cameBack: Int,
    val answeredCorrectly: Int,
    val wordsMetBefore: Int,
    val wordsMetAfter: Int,
    val wordsKnownBefore: Int,
    val wordsKnownAfter: Int,
    /** Share of all Quran words that the known words cover, 0.0 to 1.0. */
    val coverage: Double,
    /** The last ayah shown, with each of its words marked known or not; null when none. */
    val lastAyah: LastAyah?,
    val tomorrowReviews: Int,
    val tomorrowNewWords: Int,
    /** The number of the word level this session finished and the user has not seen, or null. */
    val finishedLevel: Int? = null,
)

data class LastAyah(val ayah: AyahRef, val words: List<LastAyahWord>) {
    val knownCount: Int
        get() = words.count { it.isKnown }
}

data class LastAyahWord(val key: WordKey, val text: String, val isKnown: Boolean)

/** What the screen draws. [progress] runs from 0 to 1; [remaining] counts the screens to come. */
data class SessionState(val frame: SessionFrame?, val progress: Float, val remaining: Int)

/**
 * The grades a right answer may get (Hard, Good and Easy, in that order), with how long until the
 * item returns after each. [suggested] is the grade the screen highlights.
 */
data class RatingChoices(
    val suggested: FsrsRating,
    val waitByRating: Map<FsrsRating, IntervalLabel>,
)
