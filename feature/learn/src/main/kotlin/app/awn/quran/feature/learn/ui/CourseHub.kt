@file:Suppress("TooManyFunctions") // One small composable per part of the hub.

package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.components.SettingsLinkRow
import app.awn.quran.core.ui.components.shareText
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnField
import app.awn.quran.core.ui.theme.AwnFieldColors
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.LocalColourMode
import app.awn.quran.core.ui.theme.awnFieldColors
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.core.ui.theme.softFill
import app.awn.quran.feature.learn.LearnBar
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.KnownLetters
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.PathRow
import app.awn.quran.feature.learn.course.PathState
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.formatCount
import app.awn.quran.feature.learn.session.TodayQueue

/** Everything the hub shows, already worked out. */
internal data class HubState(
    val queue: TodayQueue,
    /** Estimated minutes for [queue] at the user's pace. */
    val minutes: Int,
    val newWordsPerDay: Int,
    val path: List<PathRow>,
    val lessonTitles: Map<String, String>,
    /** For each lesson that follows a set: the word that brought it and its meaning. */
    val triggerMeanings: Map<String, Pair<WordKey, String>>,
    val wordsMet: Int,
    val wordsKnown: Int,
    val coverage: Double,
    val dueAyahs: Int,
    val meanings: MeaningsState,
    /** The tracks in the order the home page lists them. */
    val tracks: List<TrackSummary>,
    /** The sayings for the card, starting on today's; null when there are no snippets. */
    val sayings: SayingDeck? = null,
    /** The unit the user left in the middle most recently; null when there is none. */
    val continueUnit: ContinueUnit? = null,
    /** The next Reading lesson; null when the user reads already or has finished Reading. */
    val nextLesson: NextLesson? = null,
    val letters: KnownLetters = KnownLetters(emptyList(), emptySet()),
    /** The first new words of today, shown under the plan. */
    val newWordKeys: List<WordKey> = emptyList(),
)

/** Whether the word meanings the course needs are on the phone. */
internal enum class MeaningsState {
    Ready,
    Missing,
    Downloading,
}

// One callback per row of the hub.
@Suppress("LongParameterList")
internal class HubActions(
    val onStart: () -> Unit,
    val onProgress: () -> Unit,
    val onWordList: () -> Unit,
    val onQuiz: () -> Unit,
    val onTrack: (LearnTrack) -> Unit,
    val onReadingProgress: () -> Unit,
    val onReviseAyahs: () -> Unit,
    val onNewWordsPerDay: (Int) -> Unit,
    val onSources: () -> Unit,
    val onDownloadMeanings: () -> Unit,
    val onLesson: (String) -> Unit,
    val onChangeChoices: () -> Unit,
    val onContinueUnit: (ContinueUnit) -> Unit = {},
    val onStartLesson: (String) -> Unit = {},
    val onMore: () -> Unit = {},
)

/**
 * The Learn tab. It opens with the one thing to do next: the next lesson for someone learning to
 * read, today's words for everyone else. The course, the day's saying and the rest come below it.
 */
@Composable
internal fun CourseHub(
    state: HubState,
    actions: HubActions,
    modifier: Modifier = Modifier,
    barActions: @Composable RowScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.saying_share)
    Column(modifier = modifier.fillMaxSize()) {
        LearnBar(title = stringResource(R.string.learn_title), actions = barActions)
        Column(
            modifier =
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = AwnSpacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
        ) {
            if (state.nextLesson != null) {
                ReaderInTraining(state, state.nextLesson, actions)
            } else {
                TodayBlock(state, actions)
            }
            state.continueUnit
                ?.takeIf { it.lessonId != state.nextLesson?.unit?.id }
                ?.let { card -> ContinueCard(card, onOpen = { actions.onContinueUnit(card) }) }
            GroupHeading(stringResource(R.string.track_heading))
            state.tracks.forEach { TrackRow(it, state, actions) }
            state.sayings?.let { deck ->
                DailySayingCard(
                    deck = deck,
                    onShare = { saying -> shareText(context, saying.shareText, shareTitle) },
                )
            }
            SettingsLinkRow(
                label = stringResource(R.string.home_more),
                icon = R.drawable.ic_learn_trend,
                onClick = actions.onMore,
            )
        }
    }
}

/** The next Reading lesson, the letters known so far, and today's words once there are any. */
@Composable
private fun ReaderInTraining(state: HubState, lesson: NextLesson, actions: HubActions) {
    NextLessonBlock(
        lesson = lesson,
        isStarted = state.continueUnit?.lessonId == lesson.unit.id,
        onStart = { actions.onStartLesson(lesson.unit.id) },
    )
    if (state.letters.known.size < state.letters.all.size) {
        GroupHeading(knownLettersTitle(state.letters))
        KnownLettersGrid(state.letters)
    }
    if (!state.queue.isEmpty) {
        SettingsLinkRow(
            label = stringResource(R.string.home_words_today),
            value = planSummary(state.queue),
            icon = R.drawable.ic_learn_list,
            onClick = actions.onStart,
        )
    }
}

/** A track on the hub: its name, and the next lesson or what to finish before it. */
@Composable
private fun TrackRow(summary: TrackSummary, state: HubState, actions: HubActions) {
    val isWords = summary.track == LearnTrack.Words
    SettingsLinkRow(
        label = trackName(summary.track),
        value = if (isWords) wordsDetail(summary, state) else trackDetail(summary),
        icon = if (isWords) R.drawable.ic_learn_list else R.drawable.ic_learn_lessons,
        onClick = { actions.onTrack(summary.track) },
    )
}

@Composable
private fun wordsDetail(summary: TrackSummary, state: HubState): String =
    if (summary.opensAfterReadingPart != null && state.wordsMet == 0) {
        stringResource(R.string.track_opens_after, summary.opensAfterReadingPart)
    } else {
        pluralStringResource(
            R.plurals.course_word_list_detail,
            state.wordsMet,
            state.wordsMet,
            state.wordsKnown,
        )
    }

@Composable
internal fun trackDetail(summary: TrackSummary): String {
    val opensAfter = summary.opensAfterReadingPart
    val next = summary.next
    val part = next?.part
    return when {
        opensAfter != null -> stringResource(R.string.track_opens_after, opensAfter)
        part != null ->
            stringResource(R.string.track_next_part, part.number, summary.partCount, part.title)
        next != null ->
            stringResource(R.string.track_next_unit, next.number, summary.unitCount, next.title)
        else -> pluralStringResource(R.plurals.track_all_done, summary.unitCount, summary.unitCount)
    }
}

/** The card of today's work: the green field, a raised surface in every colour mode. */
@Composable
internal fun todayCardColours(): AwnFieldColors =
    awnFieldColors(AwnField.Green, LocalColourMode.current)

@Composable
internal fun MeaningsNeeded(meanings: MeaningsState, onDownload: () -> Unit) {
    val card = todayCardColours()
    Text(
        text = stringResource(R.string.course_meanings_title),
        style = AwnTypography.lead,
        color = card.content,
    )
    if (meanings == MeaningsState.Downloading) {
        Text(
            text = stringResource(R.string.course_meanings_waiting),
            style = AwnTypography.body,
            color = card.content,
        )
    } else {
        AwnButton(
            label = stringResource(R.string.course_meanings_download),
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
            containerColor = card.content,
            contentColor = card.background,
        )
    }
}

@Composable
internal fun planSummary(queue: TodayQueue): String {
    val parts = mutableListOf<String>()
    if (queue.reviewCount > 0) {
        parts +=
            pluralStringResource(
                R.plurals.course_today_reviews,
                queue.reviewCount,
                queue.reviewCount,
            )
    }
    if (queue.newWordCount > 0)
        parts +=
            pluralStringResource(R.plurals.course_today_new, queue.newWordCount, queue.newWordCount)
    if (queue.lessonIds.isNotEmpty()) parts += stringResource(R.string.course_today_lesson)
    return parts.joinToString(", ")
}

/** A count as a large figure with its name under it. */
@Composable
internal fun CountFigure(count: Int, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = formatCount(count), style = AwnTypography.title, color = color)
        Text(text = label, style = AwnTypography.small, color = color)
    }
}

/**
 * One step of the path: a marker, the title with a detail and an optional thin bar under it, and
 * "Today" when it is in today's plan.
 */
@Composable
internal fun StepRow(
    state: PathState,
    title: String,
    detail: String?,
    isToday: Boolean,
    onClick: (() -> Unit)?,
    /** How far the user has reached, from 0 to 1; no bar when null. */
    progress: Float? = null,
) {
    val field = Awn.field
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = AwnSpacing.settingsRowTall)
                .clip(AwnShapes.control)
                .then(
                    if (state == PathState.Next) Modifier.background(field.softFill) else Modifier,
                )
                .then(
                    if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
                    else Modifier,
                )
                .padding(horizontal = AwnSpacing.small, vertical = AwnSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        StepMarker(state)
        Column(modifier = Modifier.weight(1f)) {
            RichText(title, style = AwnTypography.bodyStrong)
            detail?.let { RichText(it, style = AwnTypography.small, color = field.mutedContent) }
            progress?.let { ThinProgressBar(it) }
        }
        if (isToday) {
            Text(
                text = stringResource(R.string.course_today_tag),
                style = AwnTypography.bodyStrong,
                color = field.content,
            )
        }
    }
}

@Composable
private fun StepMarker(state: PathState) {
    val field = Awn.field
    val fill =
        when (state) {
            PathState.Done -> field.buttonFill
            PathState.Next -> field.content
            PathState.Upcoming -> field.softFill
        }
    Box(
        modifier = Modifier.size(AwnSpacing.iconSize).clip(CircleShape).background(fill),
        contentAlignment = Alignment.Center,
    ) {
        if (state == PathState.Done) {
            Icon(
                painter = painterResource(UiR.drawable.ic_ui_check),
                contentDescription = null,
                tint = field.onButton,
                modifier = Modifier.size(AwnSpacing.smallIconSize),
            )
        }
    }
}
