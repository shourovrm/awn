package app.awn.quran.feature.learn.session

import app.awn.quran.feature.learn.course.CourseChoices
import app.awn.quran.feature.learn.course.CoursePlanner
import app.awn.quran.feature.learn.course.SittingChanges
import app.awn.quran.feature.learn.progress.LearnClock
import app.awn.quran.feature.learn.words.WordCourseRepository

/** Where the screens of a sitting come from: today's queue, or the fixed list of a quiz. */
interface SessionSource {
    /** The next thing to show, or null when nothing is left. */
    suspend fun next(): QueueItem?

    /** Screens still to come, including the item [next] gave that is not yet answered. */
    suspend fun remaining(): Int

    /** New words still to come today, including the one on screen. */
    suspend fun newWordsLeft(): Int

    /** The item on screen was answered. */
    fun answered(item: ItemRef)

    /** [item] cannot be shown on this phone now; it is not given again in this sitting. */
    fun skipped(item: ItemRef)

    /**
     * The new word [rank] was met. Its first question waits while anything else is left, and the
     * count of reviews between new words starts again.
     */
    fun newWordShown(rank: Int)
}

/** Today's work, read again from the database before every screen. */
class TodaySource(
    private val repository: WordCourseRepository,
    private val planner: CoursePlanner,
    private val choices: CourseChoices,
    private val clock: LearnClock,
    private val extraNewWords: Int = 0,
) : SessionSource {
    private var justAnswered: ItemRef? = null
    private var reviewsSinceNewWord = 0
    private val unavailable = mutableSetOf<ItemRef>()

    override suspend fun next(): QueueItem? =
        StudyQueue.next(today(), clock.now().toEpochMilli(), reviewsSinceNewWord, justAnswered)

    override suspend fun remaining(): Int = today().remaining

    override suspend fun newWordsLeft(): Int = today().newWordCount

    override fun answered(item: ItemRef) {
        justAnswered = item
        reviewsSinceNewWord++
    }

    override fun skipped(item: ItemRef) {
        unavailable += item
    }

    override fun newWordShown(rank: Int) {
        justAnswered = ItemRef.Word(rank)
        reviewsSinceNewWord = 0
    }

    private suspend fun today(): TodayQueue =
        planner.queue(
            repository.snapshot(),
            repository.todayCounts(),
            choices,
            clock.now().atZone(clock.zone()),
            SittingChanges(extraNewWords, unavailable.toSet()),
        )
}

/**
 * A quiz the user started: [items] once each, in order. An item is done once it was answered or
 * skipped.
 */
class FixedSource(private val items: List<ItemRef>) : SessionSource {
    private var doneCount = 0

    override suspend fun next(): QueueItem? =
        items.getOrNull(doneCount)?.let { QueueItem.Ask(it, dueMillis = 0, isRepeating = false) }

    override suspend fun remaining(): Int = items.size - doneCount

    override suspend fun newWordsLeft(): Int = 0

    override fun answered(item: ItemRef) {
        doneCount++
    }

    override fun skipped(item: ItemRef) {
        doneCount++
    }

    // A quiz never shows a new word.
    override fun newWordShown(rank: Int) = Unit
}
