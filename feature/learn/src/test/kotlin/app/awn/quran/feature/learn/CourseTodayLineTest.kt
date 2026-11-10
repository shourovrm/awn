package app.awn.quran.feature.learn

import app.awn.quran.feature.learn.session.ItemRef
import app.awn.quran.feature.learn.session.Pace
import app.awn.quran.feature.learn.session.QueueItem
import app.awn.quran.feature.learn.session.TodayQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What the Learn row on the Quran tab's Today list says about the course. The row is one of at most
 * two Today rows, so the course and the ayah revision share the one Learn row: it shows the
 * course's time and new words when the course has started, and nothing for the course otherwise.
 */
class CourseTodayLineTest {

    private val pace = Pace.Default

    private fun queue(newWords: Int, reviews: Int): TodayQueue =
        TodayQueue(
            lessonId = null,
            repeating = emptyList(),
            reviews =
                List(reviews) {
                    QueueItem.Ask(ItemRef.Word(rank = 100 + it), dueMillis = 0, isRepeating = false)
                },
            newWords = List(newWords) { it + 1 },
        )

    @Test
    fun aStartedCourseGivesItsMinutesNewWordsAndReviews() {
        val today = queue(newWords = 10, reviews = 3)

        val line = courseTodayLine(today, pace, courseStarted = true)

        assertEquals(
            CourseTodayLine(minutes = today.minutes(pace), newWords = 10, reviews = 3),
            line,
        )
    }

    @Test
    fun aCourseThatHasNotStartedGivesNoLine() {
        assertNull(courseTodayLine(queue(newWords = 10, reviews = 0), pace, courseStarted = false))
    }

    @Test
    fun anEmptyDayGivesNoLine() {
        assertNull(courseTodayLine(TodayQueue.Empty, pace, courseStarted = true))
    }
}
