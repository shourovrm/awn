package app.awn.quran.feature.learn.ui

import app.awn.quran.core.data.WordKey
import app.awn.quran.feature.learn.course.CourseChoices
import app.awn.quran.feature.learn.course.CourseContent
import app.awn.quran.feature.learn.course.CoursePath
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.LearnTracks
import app.awn.quran.feature.learn.course.PathInput
import app.awn.quran.feature.learn.course.PathRow
import app.awn.quran.feature.learn.course.TrackInput
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.course.knownLetters
import app.awn.quran.feature.learn.course.minutesOf
import app.awn.quran.feature.learn.session.IntervalLabel
import app.awn.quran.feature.learn.session.TodayQueue
import app.awn.quran.feature.learn.session.WordInfoSource
import app.awn.quran.feature.learn.words.CourseSnapshot
import app.awn.quran.feature.learn.words.WordFrequency
import app.awn.quran.feature.learn.words.WordProgress
import app.awn.quran.feature.learn.words.WordStatus
import app.awn.quran.feature.learn.words.wordAyahsOf
import java.time.ZoneId

/** The generated course data and the figures every course screen builds its state from. */
internal class CourseLookups(
    val content: CourseContent,
    val frequency: WordFrequency,
    val infoSource: WordInfoSource,
    val languageCode: String,
)

// The hub reads one value from each source; a parameter object would only rename them.
@Suppress("LongParameterList")
internal suspend fun buildHubState(
    lookups: CourseLookups,
    snapshot: CourseSnapshot,
    queue: TodayQueue,
    minutes: Int,
    choices: CourseChoices,
    dueAyahs: Int,
    meanings: MeaningsState,
): HubState {
    val path =
        CoursePath.build(
            PathInput(
                content = lookups.content,
                frequency = lookups.frequency,
                metRanks = snapshot.wordCards.keys,
                knownRanks = snapshot.knownRanks.toSet(),
                doneLessonIds = snapshot.doneLessonIds,
                includeLetters = choices.includeLetters,
                queue = queue,
            ),
        )
    val input = trackInput(lookups, snapshot, choices)
    val tracks = tracksInOrder(choices.includeLetters).map { LearnTracks.summary(it, input) }
    return HubState(
        queue = queue,
        minutes = minutes,
        newWordsPerDay = choices.newWordsPerDay,
        path = path,
        lessonTitles = lessonTitles(lookups),
        triggerMeanings = triggerMeanings(lookups, path),
        wordsMet = snapshot.wordsMet,
        wordsKnown = snapshot.wordsKnown,
        coverage = WordProgress.coverage(snapshot.knownRanks, lookups.frequency),
        dueAyahs = dueAyahs,
        meanings = meanings,
        tracks = tracks,
        nextLesson = if (choices.includeLetters) nextReadingLesson(tracks, lookups) else null,
        letters = knownLetters(lookups.content, snapshot.doneLessonIds),
        newWordKeys = queue.newWords.take(SHOWN_NEW_WORDS).map(lookups.frequency::representative),
    )
}

/** Someone learning to read sees Reading first; someone who reads sees the words first. */
private fun tracksInOrder(includeLetters: Boolean): List<LearnTrack> =
    if (includeLetters) {
        listOf(LearnTrack.Reading, LearnTrack.Words, LearnTrack.Grammar, LearnTrack.Tajweed)
    } else {
        listOf(LearnTrack.Words, LearnTrack.Grammar, LearnTrack.Tajweed, LearnTrack.Reading)
    }

private fun nextReadingLesson(tracks: List<TrackSummary>, lookups: CourseLookups): NextLesson? {
    val unit = tracks.first { it.track == LearnTrack.Reading }.next ?: return null
    val lesson = checkNotNull(lookups.content.lesson(unit.id))
    return NextLesson(unit, minutesOf(lesson.text(lookups.languageCode)))
}

internal fun trackInput(
    lookups: CourseLookups,
    snapshot: CourseSnapshot,
    choices: CourseChoices,
): TrackInput =
    TrackInput(
        content = lookups.content,
        languageCode = lookups.languageCode,
        doneLessonIds = snapshot.doneLessonIds,
        includeLetters = choices.includeLetters,
    )

private fun lessonTitles(lookups: CourseLookups): Map<String, String> =
    lookups.content.lessons.associate { it.id to it.text(lookups.languageCode).title }

// A grammar lesson sits after the set that brought it; the row names the word that did.
private suspend fun triggerMeanings(
    lookups: CourseLookups,
    path: List<PathRow>,
): Map<String, Pair<WordKey, String>> =
    path
        .filterIsInstance<PathRow.LessonStep>()
        .mapNotNull { row -> triggerMeaning(lookups, row) }
        .toMap()

private suspend fun triggerMeaning(
    lookups: CourseLookups,
    row: PathRow.LessonStep,
): Pair<String, Pair<WordKey, String>>? {
    val rank = row.triggerRank ?: return null
    return lookups.infoSource.info(rank)?.let { info ->
        row.lessonId to (lookups.frequency.representative(rank) to info.meaning)
    }
}

/** One row per form, most frequent first; the meaning is empty when the phone has none. */
internal suspend fun buildWordListRows(
    lookups: CourseLookups,
    snapshot: CourseSnapshot,
): List<WordListRow> =
    (1..lookups.frequency.formCount).map { rank ->
        val card = snapshot.wordCards[rank]
        WordListRow(
            rank = rank,
            key = lookups.frequency.representative(rank),
            meaning = lookups.infoSource.info(rank)?.meaning.orEmpty(),
            status = WordProgress.statusOf(card),
            isWeak = card != null && WordProgress.isWeak(card),
        )
    }

private const val SHOWN_NEW_WORDS = 5
private const val SHOWN_AYAH_COUNT = 3

internal suspend fun buildWordDetails(
    lookups: CourseLookups,
    snapshot: CourseSnapshot,
    rank: Int,
    nowMillis: Long,
): WordDetails {
    val card = snapshot.wordCards[rank]
    val status = WordProgress.statusOf(card)
    val ayahs = wordAyahsOf(lookups.frequency.occurrences(rank)).take(SHOWN_AYAH_COUNT)
    return WordDetails(
        rank = rank,
        key = lookups.frequency.representative(rank),
        meaning = lookups.infoSource.info(rank)?.meaning.orEmpty(),
        status = status,
        isWeak = card != null && WordProgress.isWeak(card),
        occurrences = lookups.frequency.occurrenceCount(rank),
        returnsIn =
            card
                ?.takeIf { status == WordStatus.Known }
                ?.let { IntervalLabel.between(nowMillis, it.due, ZoneId.systemDefault()) },
        ayahs = ayahs,
        isQueued = rank in snapshot.queuedRanks,
    )
}
