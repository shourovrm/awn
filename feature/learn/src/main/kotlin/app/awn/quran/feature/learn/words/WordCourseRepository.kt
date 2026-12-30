package app.awn.quran.feature.learn.words

import androidx.room.withTransaction
import app.awn.quran.core.data.fsrs.FsrsCard
import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.core.data.fsrs.FsrsScheduler
import app.awn.quran.core.data.fsrs.FsrsState
import app.awn.quran.core.data.fsrs.StudyDay
import app.awn.quran.feature.learn.course.LegacyLessonProgress
import app.awn.quran.feature.learn.course.TodayCounts
import app.awn.quran.feature.learn.data.GrammarCardEntity
import app.awn.quran.feature.learn.data.LearnDatabase
import app.awn.quran.feature.learn.data.LearnSetEntity
import app.awn.quran.feature.learn.data.LearnStepEntity
import app.awn.quran.feature.learn.data.LessonDoneEntity
import app.awn.quran.feature.learn.data.QueuedWordEntity
import app.awn.quran.feature.learn.data.StepItemKind
import app.awn.quran.feature.learn.data.StepOutcome
import app.awn.quran.feature.learn.data.WordCardEntity
import app.awn.quran.feature.learn.progress.LearnClock
import app.awn.quran.feature.learn.session.Pace
import app.awn.quran.feature.learn.session.PaceMeasurement
import app.awn.quran.feature.learn.session.QuestionType
import app.awn.quran.feature.learn.session.StepKind
import app.awn.quran.feature.learn.session.StepTiming
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** Everything the course screens and the planner read, at one moment. */
data class CourseSnapshot(
    val wordCards: Map<Int, WordCard>,
    val queuedRanks: List<Int>,
    val grammarCards: Map<String, GrammarCardEntity>,
    val doneLessonIds: Set<String>,
    val sets: Map<Int, LearnSetEntity>,
) {
    val wordsMet: Int
        get() = wordCards.size

    val knownRanks: List<Int>
        get() = wordCards.values.filter(WordProgress::isKnown).map { it.rank }

    val wordsKnown: Int
        get() = knownRanks.size

    companion object {
        val Empty = CourseSnapshot(emptyMap(), emptyList(), emptyMap(), emptySet(), emptyMap())
    }
}

/** One finished step as the repository logs it; [millis] is how long the user took. */
data class FinishedStep(
    val kind: StepKind,
    val itemKind: String,
    val item: String,
    val questionType: QuestionType?,
    val outcome: String,
    val millis: Long,
    val isOwnQuiz: Boolean = false,
)

/**
 * The word course in the learning database: which words the user has met and how well they are
 * remembered, the grammar points, the finished lessons, the sets and the timing of every step.
 *
 * A met word is saved with its card due at once, so it repeats within the sitting until it is
 * answered right. Words and grammar points use FSRS with a desired retention of [DESIRED_RETENTION]
 * and the scheduler's default learning steps (one minute, then ten), so a word answered wrong comes
 * back within minutes and a word answered right in both steps leaves for days.
 *
 * The database keys a word by its packed key (see [PackedWordKey]), the key of the word that
 * represents its form. The callers keep working with ranks, so this class converts between the two
 * with [frequency], the list that ranks the forms.
 */
// One entry point per thing a session or a screen records or reads.
@Suppress("TooManyFunctions")
class WordCourseRepository(
    private val database: LearnDatabase,
    private val frequency: suspend () -> WordFrequency,
    private val clock: LearnClock = LearnClock.System,
    private val scheduler: FsrsScheduler = wordScheduler(clock.zone),
) {
    private val dao = database.wordDao()

    fun observeSnapshot(): Flow<CourseSnapshot> =
        combine(
            dao.observeWordCards(),
            dao.observeQueuedWords(),
            dao.observeGrammarCards(),
            dao.observeDoneLessons(),
            dao.observeSets(),
        ) { cards, queued, grammar, done, sets ->
            CourseSnapshot(
                wordCards =
                    cards.map { it.toWordCard() }.sortedBy { it.rank }.associateBy { it.rank },
                queuedRanks = queued.map { rankOfWordKey(it.word) },
                grammarCards = grammar.associateBy { it.lessonId },
                doneLessonIds =
                    LegacyLessonProgress.withCarriedOver(done.map { it.lessonId }.toSet()),
                sets = sets.associateBy { it.number },
            )
        }

    suspend fun snapshot(): CourseSnapshot = observeSnapshot().first()

    /** When word [rank] would be due after each rating, without changing the card. */
    suspend fun previewWord(rank: Int): Map<FsrsRating, Long> {
        val card = checkNotNull(cardOf(rank)) { "Word $rank was never met." }
        return dueAfterEachRating(card.toFsrsCard())
    }

    /** When grammar point [lessonId] would be due after each rating, without changing the card. */
    suspend fun previewGrammar(lessonId: String): Map<FsrsRating, Long> {
        val existing = dao.findGrammarCard(lessonId)
        val card = existing?.toFsrsCard() ?: scheduler.newCard(clock.now().toEpochMilli())
        return dueAfterEachRating(card)
    }

    private fun dueAfterEachRating(card: FsrsCard): Map<FsrsRating, Long> {
        val nowMillis = clock.now().toEpochMilli()
        return FsrsRating.entries.associateWith { rating ->
            scheduler.reviewCard(card, rating, nowMillis).dueMillis
        }
    }

    /**
     * Records that [rank] was shown to the user for the first time. The card is due at once, so the
     * word repeats within the sitting until it is answered.
     */
    suspend fun meet(rank: Int) {
        val nowMillis = clock.now().toEpochMilli()
        database.withTransaction {
            if (cardOf(rank) != null) return@withTransaction
            insertNewWordCard(rank, nowMillis)
        }
    }

    /**
     * The user says a new word is already known: it is met and rated [FsrsRating.Easy] in one
     * transaction, so it is not asked again as new. Returns the epoch milliseconds it is due next.
     */
    suspend fun meetAsKnown(rank: Int, step: FinishedStep): Long {
        val nowMillis = clock.now().toEpochMilli()
        return database.withTransaction {
            check(cardOf(rank) == null) { "Word $rank was already met." }
            val card = insertNewWordCard(rank, nowMillis)
            saveWordRating(card, FsrsRating.Easy, step, nowMillis)
        }
    }

    private suspend fun insertNewWordCard(rank: Int, nowMillis: Long): WordCard {
        val card =
            WordCard(
                rank = rank,
                stability = null,
                difficulty = null,
                due = nowMillis,
                lastReview = null,
                reps = 0,
                lapses = 0,
                state = FsrsState.Learning.value,
                step = 0,
                metAt = nowMillis,
                lastQuestionType = null,
            )
        dao.upsertWordCard(card.toEntity())
        dao.unqueueWord(wordKeyOf(rank))
        updateSetOf(rank, nowMillis)
        return card
    }

    /** Adds a word from the Quran screen to the words taught next, unless it is already met. */
    suspend fun queueWord(rank: Int) {
        database.withTransaction {
            if (cardOf(rank) == null) {
                dao.queueWord(QueuedWordEntity(wordKeyOf(rank), clock.now().toEpochMilli()))
            }
        }
    }

    /**
     * Takes a word out of the course: its queue entry and, when the user has already met it, its
     * card. The rows are returned unchanged so [restoreWord] can put them back exactly. Lesson
     * steps and set records stay, because they describe what happened and not what is scheduled.
     */
    suspend fun removeWord(rank: Int): RemovedWordRows = database.withTransaction {
        val key = wordKeyOf(rank)
        val removed = RemovedWordRows(dao.findQueuedWord(key), dao.findWordCard(key))
        dao.unqueueWord(key)
        dao.deleteWordCard(key)
        removed
    }

    /** Puts back the rows [removeWord] took out. */
    suspend fun restoreWord(removed: RemovedWordRows) {
        database.withTransaction {
            removed.queued?.let { dao.queueWord(it) }
            removed.card?.let { dao.upsertWordCard(it) }
        }
    }

    /**
     * Rates one answer about [rank] in a session and logs the step. Returns the epoch milliseconds
     * at which the word is due next.
     */
    suspend fun rateWord(rank: Int, rating: FsrsRating, step: FinishedStep): Long {
        val nowMillis = clock.now().toEpochMilli()
        return database.withTransaction {
            val existing = checkNotNull(cardOf(rank)) { "Word $rank was never met." }
            saveWordRating(existing, rating, step, nowMillis)
        }
    }

    /** Applies [rating] to the card of a word, saves the card and logs the step. */
    private suspend fun saveWordRating(
        card: WordCard,
        rating: FsrsRating,
        step: FinishedStep,
        nowMillis: Long,
    ): Long {
        val after = scheduler.reviewCard(card.toFsrsCard(), rating, nowMillis)
        val wasReview = card.state == FsrsState.Review.value
        val saved =
            card.copy(
                stability = after.stability,
                difficulty = after.difficulty,
                due = after.dueMillis,
                lastReview = nowMillis,
                reps = card.reps + 1,
                lapses = card.lapses + if (wasReview && rating == FsrsRating.Again) 1 else 0,
                state = after.state.value,
                step = after.step,
                lastQuestionType = step.questionType?.stored ?: card.lastQuestionType,
            )
        dao.upsertWordCard(saved.toEntity())
        dao.insertStep(step.toEntity(nowMillis))
        return after.dueMillis
    }

    /**
     * Rates the check of a grammar lesson; the first rating creates the grammar card. Returns the
     * epoch milliseconds at which the point is due next.
     */
    suspend fun rateGrammar(lessonId: String, rating: FsrsRating, step: FinishedStep): Long {
        val nowMillis = clock.now().toEpochMilli()
        return database.withTransaction {
            val existing = dao.findGrammarCard(lessonId)
            val before = existing?.toFsrsCard() ?: scheduler.newCard(nowMillis)
            val after = scheduler.reviewCard(before, rating, nowMillis)
            val wasReview = existing?.state == FsrsState.Review.value
            dao.upsertGrammarCard(
                GrammarCardEntity(
                    lessonId = lessonId,
                    stability = checkNotNull(after.stability),
                    difficulty = checkNotNull(after.difficulty),
                    due = after.dueMillis,
                    lastReview = nowMillis,
                    reps = (existing?.reps ?: 0) + 1,
                    lapses =
                        (existing?.lapses ?: 0) +
                            if (wasReview && rating == FsrsRating.Again) 1 else 0,
                    state = after.state.value,
                    step = after.step,
                ),
            )
            dao.insertStep(step.toEntity(nowMillis))
            after.dueMillis
        }
    }

    /** Logs a step that moves no card: a new word shown, a lesson read, a self-started quiz. */
    suspend fun logStep(step: FinishedStep) {
        dao.insertStep(step.toEntity(clock.now().toEpochMilli()))
    }

    suspend fun finishLesson(lessonId: String, step: FinishedStep) {
        val nowMillis = clock.now().toEpochMilli()
        database.withTransaction {
            dao.markLessonDone(LessonDoneEntity(lessonId, nowMillis))
            dao.insertStep(step.toEntity(nowMillis))
        }
    }

    /**
     * Marks lessons the user already knows as done. No steps are logged, because a lesson that was
     * never read would distort the measured pace.
     */
    suspend fun markLessonsKnown(lessonIds: List<String>) {
        val nowMillis = clock.now().toEpochMilli()
        database.withTransaction {
            lessonIds.forEach { dao.markLessonDone(LessonDoneEntity(it, nowMillis)) }
        }
    }

    /** What the database says about today: counted from the start of the study day. */
    suspend fun todayCounts(): TodayCounts {
        val since = studyDayStartMillis()
        return TodayCounts(
            newWordsMet = dao.countWordsMetSince(since),
            reviewsDone = dao.countReviewsSince(since),
            lessonsDone = dao.countGrammarLessonsDoneSince(since),
        )
    }

    private fun studyDayStartMillis(): Long {
        val zone = clock.zone()
        return StudyDay.startOf(StudyDay.of(clock.now(), zone), zone).toEpochMilli()
    }

    /**
     * The user's pace from the timings of their latest steps, or the defaults when there are none.
     */
    suspend fun pace(): Pace =
        PaceMeasurement.estimate(
            dao.recentTimings(PACE_STEP_WINDOW).map {
                StepTiming(StepKind.fromStored(it.kind), it.millis)
            },
        )

    private suspend fun updateSetOf(rank: Int, nowMillis: Long) {
        val number = LearnSets.numberOf(rank)
        val existing = dao.findSet(number)
        val range = LearnSets.ranksOf(number)
        val metInSet = range.count { cardOf(it) != null }
        val finishedAt = if (metInSet == range.count()) nowMillis else null
        dao.upsertSet(
            LearnSetEntity(
                number = number,
                startedAt = existing?.startedAt ?: nowMillis,
                finishedAt = existing?.finishedAt ?: finishedAt,
            ),
        )
    }

    /**
     * The packed key that stores the word of [rank]: the key of the word that represents its form.
     */
    private suspend fun wordKeyOf(rank: Int): Int =
        PackedWordKey.pack(frequency().representative(rank))

    private suspend fun rankOfWordKey(word: Int): Int =
        frequency().rankOf(PackedWordKey.unpack(word))

    private suspend fun cardOf(rank: Int): WordCard? =
        dao.findWordCard(wordKeyOf(rank))?.toWordCard()

    private suspend fun WordCardEntity.toWordCard(): WordCard =
        WordCard(
            rank = rankOfWordKey(word),
            stability = stability,
            difficulty = difficulty,
            due = due,
            lastReview = lastReview,
            reps = reps,
            lapses = lapses,
            state = state,
            step = step,
            metAt = metAt,
            lastQuestionType = lastQuestionType,
        )

    private suspend fun WordCard.toEntity(): WordCardEntity =
        WordCardEntity(
            word = wordKeyOf(rank),
            stability = stability,
            difficulty = difficulty,
            due = due,
            lastReview = lastReview,
            reps = reps,
            lapses = lapses,
            state = state,
            step = step,
            metAt = metAt,
            lastQuestionType = lastQuestionType,
        )

    private suspend fun FinishedStep.toEntity(at: Long) =
        LearnStepEntity(
            at = at,
            kind = kind.stored,
            itemKind = itemKind,
            item = storedItem(),
            questionType = questionType?.stored,
            outcome = outcome,
            millis = millis,
            isOwnQuiz = isOwnQuiz,
        )

    /** A word step names its word by rank above this class and by packed key in the database. */
    private suspend fun FinishedStep.storedItem(): String {
        if (itemKind != StepItemKind.WORD) return item
        val rank = checkNotNull(item.toIntOrNull()) { "A word step needs its rank, not '$item'." }
        return wordKeyOf(rank).toString()
    }

    companion object {
        /** Gentler than FSRS's 0.90: see docs/decisions/learn.md for the simulation behind it. */
        const val DESIRED_RETENTION = 0.85

        /** About 30 steps of each kind are enough for the median that measures a pace. */
        const val PACE_STEP_WINDOW = 120

        /**
         * The course's scheduler. Its learning steps are the defaults, one minute then ten. A day
         * is counted from 04:00 in [zone], see [StudyDay].
         */
        fun wordScheduler(zone: () -> ZoneId): FsrsScheduler =
            FsrsScheduler(
                desiredRetention = DESIRED_RETENTION,
                elapsedDays = { fromMillis, toMillis ->
                    StudyDay.daysBetween(fromMillis, toMillis, zone())
                },
            )

        /** The step of a word shown with no question, such as a new word. */
        fun seenStep(kind: StepKind, rank: Int, millis: Long) =
            FinishedStep(kind, StepItemKind.WORD, rank.toString(), null, StepOutcome.SEEN, millis)
    }
}

/** Sets of ten words by rank: set 1 is ranks 1 to 10. */
object LearnSets {
    const val SET_SIZE = 10

    fun numberOf(rank: Int): Int = (rank - 1) / SET_SIZE + 1

    fun ranksOf(number: Int): IntRange = ((number - 1) * SET_SIZE + 1)..(number * SET_SIZE)
}

/** The rows [WordCourseRepository.removeWord] deleted; either is null when the word had none. */
class RemovedWordRows(val queued: QueuedWordEntity?, val card: WordCardEntity?)
