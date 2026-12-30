package app.awn.quran.feature.learn.course

/**
 * The four parts of Learn. Reading takes a beginner from the letters to reading a whole ayah, as a
 * Qaida does; Tajweed teaches the recitation rules in seven units; Grammar holds the small rules
 * that come with the words; Words is the frequency course of ten-word sets.
 */
enum class LearnTrack {
    Reading,
    Tajweed,
    Grammar,
    Words,
}

/**
 * One lesson of a track. [number] is the number the user sees: the place in the track, or the place
 * in its [part] for a Reading lesson. [letters] are the letters it introduces, if any.
 */
data class TrackUnit(
    val id: String,
    val number: Int,
    val title: String,
    val state: PathState,
    val letters: List<String> = emptyList(),
    val part: ReadingPart? = null,
)

/** A part of the Qaida, taught in [lessonCount] lessons. */
data class ReadingPart(val number: Int, val title: String, val lessonCount: Int)

/** A track as the hub shows it: where the user is and whether it is open yet. */
data class TrackSummary(
    val track: LearnTrack,
    val doneCount: Int,
    val unitCount: Int,
    val next: TrackUnit?,
    /** Null when the track can be started now; otherwise the Reading part after which it suits. */
    val opensAfterReadingPart: Int?,
    /** How many parts the track has; 0 for a track without parts. */
    val partCount: Int = 0,
)

/** What the tracks need to know about the content and the user. */
data class TrackInput(
    val content: CourseContent,
    val languageCode: String,
    val doneLessonIds: Set<String>,
    /** True when the user chose to start with the letters, so the other tracks wait for Reading. */
    val includeLetters: Boolean,
)

object LearnTracks {

    /** Reading teaches the shaddah and the ghunnah, which the tajweed rules need, in part 11. */
    private const val TAJWEED_OPENS_AFTER_READING_PART = 11

    /** Reading reaches whole words in part 7; before it a word cannot be sounded out. */
    const val WORDS_OPEN_AFTER_READING_PART = 7

    /** The units of [track] in order. Words has no units: its sets are the course path. */
    fun units(track: LearnTrack, input: TrackInput): List<TrackUnit> {
        val lessons = lessonsOf(track, input.content)
        val firstNotDone = lessons.indexOfFirst { it.id !in input.doneLessonIds }
        return lessons.mapIndexed { index, lesson ->
            val state =
                when {
                    lesson.id in input.doneLessonIds -> PathState.Done
                    index == firstNotDone -> PathState.Next
                    else -> PathState.Upcoming
                }
            val part = partOf(lesson, lessons, input.languageCode)
            TrackUnit(
                id = lesson.id,
                number = shownNumber(lesson, part) ?: (index + 1),
                title = lesson.text(input.languageCode).title,
                state = state,
                letters = lesson.taughtLetters,
                part = part,
            )
        }
    }

    private fun partOf(
        lesson: CourseLesson,
        lessons: List<CourseLesson>,
        languageCode: String,
    ): ReadingPart? {
        val number = lesson.part ?: return null
        val text = lesson.text(languageCode)
        return ReadingPart(
            number = number,
            title = text.partTitle ?: text.title,
            lessonCount = lessons.count { it.part == number },
        )
    }

    /**
     * A part of one lesson shows the part's number, since the lesson is the whole part. Grammar
     * rules are counted through all parts, so they have no number of their own here.
     */
    private fun shownNumber(lesson: CourseLesson, part: ReadingPart?): Int? =
        when {
            part == null || lesson.course == LessonCourse.Grammar -> null
            part.lessonCount == 1 -> part.number
            else -> lesson.order
        }

    /** The track's unit that follows [lessonId], or null when it is the last one. */
    fun unitAfter(track: LearnTrack, lessonId: String, input: TrackInput): TrackUnit? {
        val units = units(track, input)
        val position = units.indexOfFirst { it.id == lessonId }
        return if (position == -1) null else units.getOrNull(position + 1)
    }

    /** The track a course lesson belongs to, or null for a lesson outside the tracks. */
    fun trackOf(lessonId: String, content: CourseContent): LearnTrack? =
        when (content.lesson(lessonId)?.course) {
            LessonCourse.Letters -> LearnTrack.Reading
            LessonCourse.Tajweed -> LearnTrack.Tajweed
            LessonCourse.Grammar -> LearnTrack.Grammar
            null -> null
        }

    fun summary(track: LearnTrack, input: TrackInput): TrackSummary {
        val units = units(track, input)
        return TrackSummary(
            track = track,
            doneCount = units.count { it.state == PathState.Done },
            unitCount = units.size,
            next = units.firstOrNull { it.state == PathState.Next },
            opensAfterReadingPart = readingPartBefore(track, input),
            partCount = units.mapNotNull { it.part?.number }.distinct().size,
        )
    }

    /** The Reading part to finish before [track], or null when the track can start now. */
    private fun readingPartBefore(track: LearnTrack, input: TrackInput): Int? {
        val part =
            when (track) {
                LearnTrack.Reading -> return null
                LearnTrack.Tajweed -> TAJWEED_OPENS_AFTER_READING_PART
                LearnTrack.Grammar,
                LearnTrack.Words -> WORDS_OPEN_AFTER_READING_PART
            }
        val canStart =
            !input.includeLetters || isReadDownTo(part, input.content, input.doneLessonIds)
        return if (canStart) null else part
    }

    /** True when every Reading lesson up to the end of [part] is done. */
    fun isReadDownTo(part: Int, content: CourseContent, doneLessonIds: Set<String>): Boolean =
        content
            .inCourse(LessonCourse.Letters)
            .filter { it.part != null && it.part <= part }
            .all { it.id in doneLessonIds }

    private fun lessonsOf(track: LearnTrack, content: CourseContent): List<CourseLesson> =
        when (track) {
            LearnTrack.Reading -> content.inCourse(LessonCourse.Letters)
            LearnTrack.Grammar -> content.inCourse(LessonCourse.Grammar)
            LearnTrack.Tajweed -> content.inCourse(LessonCourse.Tajweed)
            LearnTrack.Words -> emptyList()
        }
}
