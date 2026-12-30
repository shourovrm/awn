package app.awn.quran.feature.learn.ui

import app.awn.quran.feature.learn.course.CourseChoices
import app.awn.quran.feature.learn.course.CourseContentReader
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.StudyGoal
import app.awn.quran.feature.learn.course.snapshotOf
import app.awn.quran.feature.learn.session.FakeInfoSource
import app.awn.quran.feature.learn.session.RoundTripFrequency
import app.awn.quran.feature.learn.session.TodayQueue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the home page starts with for each kind of user. */
@RunWith(RobolectricTestRunner::class)
class HomeStateTest {

    private val content =
        CourseContentReader.parse(
            """{"formatVersion":1,"references":[],"lessons":[
            ${lesson("letters-01", "letters", part = 1)},
            ${lesson("tajweed-01", "tajweed", part = null)},
            ${lesson("grammar-01", "grammar", part = 1)}]}""",
        )
    private val lookups = CourseLookups(content, RoundTripFrequency(), FakeInfoSource(), "en")

    private fun lesson(id: String, course: String, part: Int?) =
        """{"id":"$id","course":"$course","part":$part,"order":1,"afterSet":null,"licence":"x",
            "reviewed":false,"languages":{"en":{"title":"$id","screens":[
            {"kind":"screen","title":"T","blocks":[{"type":"paragraph","text":"x"}]}]}}}"""

    private fun home(
        includeLetters: Boolean,
        goal: StudyGoal,
        done: Set<String> = emptySet(),
    ): HubState = runBlocking {
        buildHubState(
            lookups,
            snapshotOf(doneLessons = done),
            TodayQueue.Empty,
            0,
            CourseChoices(newWordsPerDay = 10, includeLetters = includeLetters, goal = goal),
            0,
            MeaningsState.Ready,
        )
    }

    private fun HubState.trackOrder() = tracks.map { it.track }

    @Test
    fun someoneLearningLettersGetsTheNextReadingLessonAndReadingFirst() {
        val state = home(includeLetters = true, goal = StudyGoal.Meaning)

        assertEquals("letters-01", state.nextLesson?.unit?.id)
        assertEquals(LearnTrack.Reading, state.trackOrder().first())
    }

    @Test
    fun someoneWhoWantsTajweedGetsItsNextLesson() {
        val state = home(includeLetters = false, goal = StudyGoal.Tajweed)

        assertEquals("tajweed-01", state.nextLesson?.unit?.id)
        assertEquals(1, state.nextLesson?.trackLessonCount)
        assertEquals(
            listOf(LearnTrack.Tajweed, LearnTrack.Words, LearnTrack.Reading, LearnTrack.Grammar),
            state.trackOrder(),
        )
    }

    @Test
    fun someoneWhoWantsMeaningStartsWithTodaysWords() {
        val state = home(includeLetters = false, goal = StudyGoal.Meaning)

        assertNull(state.nextLesson)
        assertEquals(
            listOf(LearnTrack.Words, LearnTrack.Tajweed, LearnTrack.Reading, LearnTrack.Grammar),
            state.trackOrder(),
        )
    }

    @Test
    fun finishedTajweedFallsBackToTodaysWords() {
        val state =
            home(includeLetters = false, goal = StudyGoal.Tajweed, done = setOf("tajweed-01"))

        assertNull(state.nextLesson)
    }
}
