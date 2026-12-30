package app.awn.quran.feature.learn.session

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.RootRepository
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.fsrs.FsrsRating
import app.awn.quran.feature.learn.course.CourseChoices
import app.awn.quran.feature.learn.course.CourseContent
import app.awn.quran.feature.learn.course.CoursePlanner
import app.awn.quran.feature.learn.course.LearningArabic
import app.awn.quran.feature.learn.course.ScreenKind
import app.awn.quran.feature.learn.course.TodayCounts
import app.awn.quran.feature.learn.data.StepItemKind
import app.awn.quran.feature.learn.data.StepOutcome
import app.awn.quran.feature.learn.progress.LearnClock
import app.awn.quran.feature.learn.words.CourseSnapshot
import app.awn.quran.feature.learn.words.FinishedStep
import app.awn.quran.feature.learn.words.LevelComplete
import app.awn.quran.feature.learn.words.WordCourseRepository
import app.awn.quran.feature.learn.words.WordFrequency
import app.awn.quran.feature.learn.words.WordProgress
import app.awn.quran.feature.learn.words.sameRootWordKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Everything a session reads and writes; built once by the Learn host. */
// One field per service the session reads; a smaller bundle would only hide them.
@Suppress("LongParameterList")
class SessionDependencies(
    val repository: WordCourseRepository,
    val factory: QuestionFactory,
    val content: CourseContent,
    val frequency: WordFrequency,
    val infoSource: WordInfoSource,
    val arabic: LearningArabic,
    val planner: CoursePlanner,
    val choices: CourseChoices,
    val languageCode: String,
    val clock: LearnClock = LearnClock.System,
    /** The word levels whose completion screen the user has already seen. */
    val celebratedLevels: suspend () -> Set<Int> = { emptySet() },
    /** The Word roots lookup; null leaves the new-word screen without the same-root card. */
    val roots: RootRepository? = null,
)

/**
 * Runs one sitting or quiz, one screen at a time. The screens come from [source]: today's queue, or
 * the fixed list of a quiz. [state] holds the screen to draw; the user's presses call [next],
 * [answer], [rate] and [knowNewWord].
 *
 * In today's work a wrong answer is saved at once as Again, so leaving the app loses nothing. A
 * right answer is saved only when the user taps a grade ([rate]); the grade Good is suggested. In a
 * quiz the user started ([isOwnQuiz]) answers are only logged: no card and no date changes.
 */
// One method per button on a session screen, plus the steps that build the next screen.
@Suppress("TooManyFunctions")
class SessionController(
    private val source: SessionSource,
    private val dependencies: SessionDependencies,
    private val isOwnQuiz: Boolean,
) {
    private val mutableState =
        MutableStateFlow(SessionState(frame = null, progress = 0f, remaining = 0))
    val state: StateFlow<SessionState> = mutableState

    private val repository = dependencies.repository
    private var snapshotAtStart = CourseSnapshot.Empty

    /** The item on screen, or the one last shown. */
    private var current: QueueItem? = null

    /** The index of the next screen of the current lesson. */
    private var lessonScreenIndex = 0

    private var screensDone = 0
    private var revised = 0
    private var introduced = 0
    private var cameBack = 0
    private var correct = 0
    private var lastAyahWord: WordKey? = null

    private var shownAtMillis = 0L
    private var lessonStartedAtMillis = 0L

    // How long the user took to answer, kept apart from the time spent choosing a grade.
    private var answerMillis = 0L

    /** Loads the state the questions need and shows the first screen. */
    suspend fun start() {
        snapshotAtStart = repository.snapshot()
        showNextItem()
    }

    /** The user pressed the button that moves on: Next on a reading, new word or answer screen. */
    suspend fun next() {
        when (val frame = mutableState.value.frame) {
            is SessionFrame.NewWord -> finishNewWord(frame)
            is SessionFrame.Reading -> {
                screensDone++
                lessonScreenIndex++
                showNextScreen()
            }
            is SessionFrame.Answer -> {
                // A right answer moves on through rate(); only a wrong or quiz answer has Next.
                if (frame.ratingChoices != null) return
                finishAnswer(frame)
            }
            else -> return
        }
    }

    /** The user chose option [optionIndex] of the open question, or null for "I don't know". */
    suspend fun answer(optionIndex: Int?) {
        val frame = mutableState.value.frame as? SessionFrame.Ask ?: return
        val question = frame.question
        val isRight = optionIndex == question.correctIndex
        if (isRight) correct++
        question.answerWord?.let { lastAyahWord = it }
        answerMillis = elapsedSinceShown()
        val outcome = outcomeOf(question, optionIndex)
        if (isOwnQuiz) {
            repository.logStep(stepFor(question, outcome))
            publish(
                SessionFrame.Answer(
                    question,
                    optionIndex,
                    ratingChoices = null,
                    returnsSoon = false,
                    label = frame.label,
                ),
            )
        } else if (isRight) {
            publish(
                SessionFrame.Answer(
                    question,
                    optionIndex,
                    ratingChoices = ratingChoicesFor(question),
                    returnsSoon = false,
                    label = frame.label,
                ),
            )
        } else {
            saveRating(question, FsrsRating.Again, outcome)
            cameBack++
            publish(
                SessionFrame.Answer(
                    question,
                    optionIndex,
                    ratingChoices = null,
                    returnsSoon = true,
                    label = frame.label,
                ),
            )
        }
    }

    /** The user tapped [rating] on a right answer: it is saved and the sitting moves on. */
    suspend fun rate(rating: FsrsRating) {
        val frame = mutableState.value.frame as? SessionFrame.Answer ?: return
        val choices = frame.ratingChoices
        if (choices == null || rating !in choices.waitByRating) return
        saveRating(frame.question, rating, outcomeOf(frame.question, frame.chosenIndex))
        finishAnswer(frame)
    }

    /** The user says the new word on screen is already known: it is saved as known, not asked. */
    suspend fun knowNewWord() {
        val frame = mutableState.value.frame as? SessionFrame.NewWord ?: return
        val step =
            FinishedStep(
                kind = StepKind.NewWord,
                itemKind = StepItemKind.WORD,
                item = frame.info.rank.toString(),
                questionType = null,
                outcome = StepOutcome.CORRECT,
                millis = elapsedSinceShown(),
            )
        repository.meetAsKnown(frame.info.rank, step)
        afterNewWord(frame)
    }

    private suspend fun finishNewWord(frame: SessionFrame.NewWord) {
        val rank = frame.info.rank
        repository.meet(rank)
        repository.logStep(
            WordCourseRepository.seenStep(StepKind.NewWord, rank, elapsedSinceShown()),
        )
        afterNewWord(frame)
    }

    /** A new word is met: the source counts from it, and the sitting moves on. */
    private suspend fun afterNewWord(frame: SessionFrame.NewWord) {
        introduced++
        lastAyahWord = frame.info.representative
        source.newWordShown(frame.info.rank)
        screensDone++
        showNextItem()
    }

    /** Moves on from an answer whose grade is settled. A lesson check also ends its lesson. */
    private suspend fun finishAnswer(frame: SessionFrame.Answer) {
        screensDone++
        source.answered(frame.question.subject)
        val item = current
        if (item is QueueItem.Lesson) finishLesson(item.lessonId, frame.isCorrect)
        showNextItem()
    }

    /** Shows the rest of the current lesson, or else the next item of the source. */
    private suspend fun showNextScreen() {
        val frame = (current as? QueueItem.Lesson)?.let { lessonFrame(it.lessonId) }
        if (frame == null) {
            showNextItem()
        } else {
            publish(frame)
        }
    }

    /** Shows the first screen of the next item of the source that can be shown, or ends. */
    private suspend fun showNextItem() {
        while (true) {
            val item = source.next()
            if (item == null) {
                finish()
                return
            }
            current = item
            lessonScreenIndex = 0
            val frame = frameFor(item)
            if (frame != null) {
                publish(frame)
                return
            }
            skip(item)
        }
    }

    /**
     * Passes over an item with no screen: a word whose meaning is not installed. A lesson with no
     * screen was saved as done when its screens were asked for, so the source has moved past it.
     */
    private fun skip(item: QueueItem) {
        when (item) {
            is QueueItem.Ask -> source.skipped(item.item)
            is QueueItem.NewWord -> source.skipped(ItemRef.Word(item.rank))
            is QueueItem.Lesson -> Unit
        }
    }

    private suspend fun frameFor(item: QueueItem): SessionFrame? =
        when (item) {
            is QueueItem.Lesson -> lessonFrame(item.lessonId)
            is QueueItem.NewWord -> newWordFrame(item.rank)
            is QueueItem.Ask -> askFrame(item.item)
        }

    private suspend fun newWordFrame(rank: Int): SessionFrame? {
        val info = dependencies.infoSource.info(rank) ?: return null
        val occurrences = dependencies.frequency.occurrences(rank)
        val ayahs = newWordAyahs(occurrences)
        val shown = occurrences.filter { AyahRef(it.surah, it.ayah) in ayahs }
        val metToday = repository.todayCounts().newWordsMet
        val label =
            FrameLabel.NewWord(number = metToday + 1, total = metToday + source.newWordsLeft())
        return SessionFrame.NewWord(info, ayahs, label, shown, sameRootWords(rank))
    }

    /**
     * The other words of the new word's root that the user knows or is learning; none without the
     * roots.
     */
    private suspend fun sameRootWords(rank: Int): List<WordKey> {
        val roots = dependencies.roots
        val root = roots?.rootOf(dependencies.frequency.representative(rank))
        if (roots == null || root == null) return emptyList()
        return sameRootWordKeys(
            roots.wordsOfRoot(root.id),
            dependencies.frequency,
            repository.snapshot().wordCards,
            rank,
        )
    }

    /** The shortest ayahs with the word, so they fit the screen. */
    private suspend fun newWordAyahs(occurrences: List<WordKey>): List<AyahRef> {
        val candidates = occurrences.map { AyahRef(it.surah, it.ayah) }.distinct()
        return candidates
            .map { it to dependencies.arabic.ayah(it).words.size }
            .sortedBy { it.second }
            .take(NEW_WORD_AYAHS)
            .map { it.first }
    }

    private suspend fun askFrame(item: ItemRef): SessionFrame? {
        val question = questionFor(item) ?: return null
        return SessionFrame.Ask(question, confirmWithButton = false, label = FrameLabel.None)
    }

    /**
     * The next screen of lesson [lessonId], or null when it has none left. The lesson is saved as
     * done when its last screen is passed.
     */
    @Suppress("ReturnCount") // Guards that skip a step with nothing to show.
    private suspend fun lessonFrame(lessonId: String): SessionFrame? {
        val lesson = checkNotNull(dependencies.content.lesson(lessonId)) { "No lesson $lessonId." }
        val text = lesson.text(dependencies.languageCode)
        val readings = text.screens.filter { it.kind == ScreenKind.Reading }
        if (lessonScreenIndex == 0) lessonStartedAtMillis = nowMillis()
        if (lessonScreenIndex < readings.size) {
            return SessionFrame.Reading(
                lesson,
                readings[lessonScreenIndex],
                FrameLabel.LessonScreen(lessonScreenIndex + 1, readings.size),
            )
        }
        if (lessonScreenIndex == readings.size && lesson.hasCheck) {
            val question =
                dependencies.factory.forGrammar(lesson, dependencies.languageCode) ?: return null
            return SessionFrame.Ask(question, confirmWithButton = true, label = FrameLabel.None)
        }
        finishLesson(lessonId, outcome = null)
        return null
    }

    private suspend fun questionFor(item: ItemRef): Question? =
        when (item) {
            is ItemRef.Word -> wordQuestion(item.rank)
            is ItemRef.Grammar -> grammarQuestion(item.lessonId)
        }

    /** A scheduled review is always the Arabic word; a quiz may ask a word in any type. */
    private suspend fun wordQuestion(rank: Int): Question? {
        if (!isOwnQuiz) return dependencies.factory.forReview(rank)
        val card = snapshotAtStart.wordCards[rank]
        val last = card?.lastQuestionType?.let(QuestionType::fromStored)
        val isWeak = card != null && WordProgress.isWeak(card)
        return dependencies.factory.forWord(rank, last, isWeak)
    }

    private fun grammarQuestion(lessonId: String): Question? =
        dependencies.content.lesson(lessonId)?.let {
            dependencies.factory.forGrammarReview(it, dependencies.languageCode)
        }

    private fun stepFor(question: Question, outcome: String): FinishedStep {
        val subject = question.subject
        return FinishedStep(
            kind = kindOfCurrent(),
            itemKind =
                when (subject) {
                    is ItemRef.Word -> StepItemKind.WORD
                    is ItemRef.Grammar -> StepItemKind.LESSON
                },
            item =
                when (subject) {
                    is ItemRef.Word -> subject.rank.toString()
                    is ItemRef.Grammar -> subject.lessonId
                },
            questionType = question.type,
            outcome = outcome,
            millis = answerMillis,
            isOwnQuiz = isOwnQuiz,
        )
    }

    /** Only an answer about an item due by date is a review; it counts towards the day's cap. */
    private fun kindOfCurrent(): StepKind {
        val item = current
        return if (item is QueueItem.Ask && !item.isRepeating) StepKind.Review
        else StepKind.Learning
    }

    /** Saves the grade of an answer in today's work; the card's date moves with it. */
    private suspend fun saveRating(question: Question, rating: FsrsRating, outcome: String) {
        val step = stepFor(question, outcome)
        when (val subject = question.subject) {
            is ItemRef.Word -> repository.rateWord(subject.rank, rating, step)
            is ItemRef.Grammar -> repository.rateGrammar(subject.lessonId, rating, step)
        }
        val item = current
        if (item is QueueItem.Ask && !item.isRepeating) revised++
    }

    private suspend fun finishLesson(lessonId: String, outcome: Boolean?) {
        val millis = nowMillis() - lessonStartedAtMillis
        val outcomeText =
            when (outcome) {
                null -> StepOutcome.SEEN
                true -> StepOutcome.CORRECT
                false -> StepOutcome.WRONG
            }
        val step =
            FinishedStep(StepKind.Lesson, StepItemKind.LESSON, lessonId, null, outcomeText, millis)
        repository.finishLesson(lessonId, step)
    }

    /** The grades of a right answer: how long until the item returns after Hard, Good and Easy. */
    private suspend fun ratingChoicesFor(question: Question): RatingChoices {
        val dueByRating =
            when (val subject = question.subject) {
                is ItemRef.Word -> repository.previewWord(subject.rank)
                is ItemRef.Grammar -> repository.previewGrammar(subject.lessonId)
            }
        val now = nowMillis()
        val zone = dependencies.clock.zone()
        val waits =
            listOf(FsrsRating.Hard, FsrsRating.Good, FsrsRating.Easy).associateWith { rating ->
                IntervalLabel.between(now, dueByRating.getValue(rating), zone)
            }
        return RatingChoices(suggested = FsrsRating.Good, waitByRating = waits)
    }

    private fun outcomeOf(question: Question, optionIndex: Int?): String =
        when {
            optionIndex == null -> StepOutcome.DONT_KNOW
            optionIndex == question.correctIndex -> StepOutcome.CORRECT
            else -> StepOutcome.WRONG
        }

    private suspend fun finish() {
        mutableState.value =
            SessionState(SessionFrame.Finished(summary()), progress = 1f, remaining = 0)
    }

    private suspend fun summary(): SessionSummary {
        val after = repository.snapshot()
        val tomorrow =
            dependencies.planner.queue(
                after,
                TodayCounts(newWordsMet = 0, reviewsDone = 0, lessonsDone = 0),
                dependencies.choices,
                dependencies.clock.now().atZone(dependencies.clock.zone()).plusDays(1),
            )
        return SessionSummary(
            isOwnQuiz = isOwnQuiz,
            wordsRevised = revised,
            newWords = introduced,
            cameBack = cameBack,
            answeredCorrectly = correct,
            wordsMetBefore = snapshotAtStart.wordsMet,
            wordsMetAfter = after.wordsMet,
            wordsKnownBefore = snapshotAtStart.wordsKnown,
            wordsKnownAfter = after.wordsKnown,
            coverage = WordProgress.coverage(after.knownRanks, dependencies.frequency),
            lastAyah = lastAyahSummary(after),
            tomorrowReviews = tomorrow.reviewCount,
            tomorrowNewWords = tomorrow.newWordCount,
            finishedLevel = finishedLevelOf(after),
        )
    }

    // A quiz the user started changes no card, so it never finishes a level.
    private suspend fun finishedLevelOf(after: CourseSnapshot): Int? {
        if (isOwnQuiz) return null
        return LevelComplete.toCelebrate(
                metBefore = snapshotAtStart.wordCards.keys,
                metAfter = after.wordCards.keys,
                formCount = dependencies.frequency.formCount,
                celebrated = dependencies.celebratedLevels(),
            )
            ?.number
    }

    private suspend fun lastAyahSummary(after: CourseSnapshot): LastAyah? {
        val key = lastAyahWord ?: return null
        val ayah = AyahRef(key.surah, key.ayah)
        val known = after.knownRanks.toSet()
        val words =
            dependencies.arabic.ayah(ayah).words.map {
                LastAyahWord(it.key, it.text, dependencies.frequency.rankOf(it.key) in known)
            }
        return LastAyah(ayah, words)
    }

    private suspend fun publish(frame: SessionFrame) {
        shownAtMillis = nowMillis()
        val remaining = source.remaining()
        mutableState.value = SessionState(frame, progress(remaining), remaining)
    }

    private fun progress(remaining: Int): Float {
        val total = screensDone + remaining
        return if (total == 0) 0f else screensDone.toFloat() / total
    }

    private fun elapsedSinceShown(): Long = nowMillis() - shownAtMillis

    private fun nowMillis(): Long = dependencies.clock.now().toEpochMilli()

    private companion object {
        /** A new word is shown with two ayahs, the shortest ones, so they fit the screen. */
        const val NEW_WORD_AYAHS = 2
    }
}
