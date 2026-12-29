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
import app.awn.quran.core.ui.components.AwnChoiceRow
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
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.PathRow
import app.awn.quran.feature.learn.course.PathState
import app.awn.quran.feature.learn.course.TrackSummary
import app.awn.quran.feature.learn.formatCount
import app.awn.quran.feature.learn.progress.LearnSettings
import app.awn.quran.feature.learn.session.TodayQueue
import app.awn.quran.feature.learn.settings.LessonLanguageSettingsRow
import kotlin.math.roundToInt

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
    /** Reading, Tajweed and Grammar, in that order; Words is drawn from the word figures. */
    val tracks: List<TrackSummary>,
    /** The sayings for the card, starting on today's; null when there are no snippets. */
    val sayings: SayingDeck? = null,
    /** The unit the user left in the middle most recently; null when there is none. */
    val continueUnit: ContinueUnit? = null,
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
)

private const val PERCENT = 100

/**
 * The Learn tab: the day's saying when there is one, today's work, the course path, the progress
 * and the other things to do.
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
            state.continueUnit?.let { card ->
                ContinueCard(card, onOpen = { actions.onContinueUnit(card) })
            }
            state.sayings?.let { deck ->
                DailySayingCard(
                    deck = deck,
                    onShare = { saying -> shareText(context, saying.shareText, shareTitle) },
                )
            }
            TodayCard(state, actions)
            Heading(stringResource(R.string.track_heading))
            state.tracks.forEach { TrackRow(it, actions) }
            SettingsLinkRow(
                label = trackName(LearnTrack.Words),
                value =
                    pluralStringResource(
                        R.plurals.course_word_list_detail,
                        state.wordsMet,
                        state.wordsMet,
                        state.wordsKnown,
                    ),
                icon = R.drawable.ic_learn_list,
                onClick = { actions.onTrack(LearnTrack.Words) },
            )
            Heading(stringResource(R.string.course_progress_heading))
            ProgressCard(state)
            SettingsLinkRow(
                label =
                    stringResource(
                        R.string.course_coverage_title,
                        (state.coverage * PERCENT).roundToInt(),
                    ),
                value = stringResource(R.string.course_coverage_detail),
                icon = R.drawable.ic_learn_trend,
                onClick = actions.onProgress,
            )
            Heading(stringResource(R.string.course_more_heading))
            MoreRows(state, actions)
        }
    }
}

/** A track on the hub: its name, and the next unit or what opens it. */
@Composable
private fun TrackRow(summary: TrackSummary, actions: HubActions) {
    SettingsLinkRow(
        label = trackName(summary.track),
        value = trackDetail(summary),
        icon = R.drawable.ic_learn_lessons,
        onClick = { actions.onTrack(summary.track) },
    )
}

@Composable
internal fun trackDetail(summary: TrackSummary): String {
    val opensAfter = summary.opensAfterReadingUnit
    val next = summary.next
    return when {
        opensAfter != null -> stringResource(R.string.track_opens_after, opensAfter)
        next != null ->
            stringResource(R.string.track_next_unit, next.number, summary.unitCount, next.title)
        else -> pluralStringResource(R.plurals.track_all_done, summary.unitCount, summary.unitCount)
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text = text,
        style = AwnTypography.bodyStrong,
        color = Awn.field.content,
        modifier = Modifier.padding(top = AwnSpacing.large),
    )
}

/** The card of today's work: the green field, a raised surface in every colour mode. */
@Composable
internal fun todayCardColours(): AwnFieldColors =
    awnFieldColors(AwnField.Green, LocalColourMode.current)

@Composable
private fun TodayCard(state: HubState, actions: HubActions) {
    val card = todayCardColours()
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(AwnShapes.control)
                .background(card.background)
                .padding(AwnSpacing.medium),
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        when (state.meanings) {
            MeaningsState.Ready -> TodayReady(state, actions)
            else -> MeaningsNeeded(state.meanings, actions.onDownloadMeanings)
        }
    }
}

@Composable
private fun TodayReady(state: HubState, actions: HubActions) {
    val card = todayCardColours()
    val queue = state.queue
    if (queue.isEmpty) {
        Text(
            text = stringResource(R.string.course_today_done_heading),
            style = AwnTypography.lead,
            color = card.content,
        )
        Text(
            text = stringResource(R.string.course_today_done),
            style = AwnTypography.body,
            color = card.content,
        )
        return
    }
    Text(
        text = stringResource(R.string.course_today_done_heading),
        style = AwnTypography.lead,
        color = card.content,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        CountFigure(
            count = queue.reviewCount,
            label = stringResource(R.string.figure_to_review),
            color = card.content,
        )
        CountFigure(
            count = queue.newWordCount,
            label = stringResource(R.string.figure_new),
            color = card.content,
        )
        CountFigure(
            count = state.minutes,
            label = stringResource(R.string.figure_minutes),
            color = card.content,
        )
    }
    if (queue.lessonIds.isNotEmpty()) {
        Text(
            text = stringResource(R.string.course_today_lesson),
            style = AwnTypography.body,
            color = card.content,
        )
    }
    AwnButton(
        label = stringResource(R.string.course_start),
        onClick = actions.onStart,
        modifier = Modifier.fillMaxWidth().padding(top = AwnSpacing.small),
        containerColor = card.content,
        contentColor = card.background,
    )
}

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

@Composable
private fun ProgressCard(state: HubState) {
    val colors = paperColors()
    val knownFraction = if (state.wordsMet == 0) 0f else state.wordsKnown.toFloat() / state.wordsMet
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(AwnShapes.control)
                .background(colors.background)
                .padding(AwnSpacing.medium),
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        Text(
            text = formatCount(state.wordsKnown),
            style = AwnTypography.title,
            color = colors.content,
        )
        Text(
            text =
                pluralStringResource(R.plurals.course_words_known, state.wordsMet, state.wordsMet),
            style = AwnTypography.body,
            color = colors.content,
        )
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = AwnSpacing.small)
                    .clip(AwnShapes.wordBlock)
                    .background(colors.softFill),
        ) {
            Box(
                modifier =
                    Modifier.fillMaxWidth(knownFraction)
                        .heightIn(min = AwnSpacing.small)
                        .background(colors.buttonFill),
            )
        }
        Text(
            text = stringResource(R.string.course_legend_known, state.wordsKnown),
            style = AwnTypography.small,
            color = colors.content,
        )
        Text(
            text = stringResource(R.string.course_legend_met, state.wordsMet - state.wordsKnown),
            style = AwnTypography.small,
            color = colors.content,
        )
    }
}

@Composable
private fun MoreRows(state: HubState, actions: HubActions) {
    SettingsLinkRow(
        label = stringResource(R.string.course_quiz),
        icon = R.drawable.ic_learn_quiz,
        onClick = actions.onQuiz,
    )
    SettingsLinkRow(
        label = stringResource(R.string.course_revise_ayahs),
        value = pluralStringResource(R.plurals.course_ayahs_due, state.dueAyahs, state.dueAyahs),
        icon = R.drawable.ic_learn_quiz,
        onClick = actions.onReviseAyahs,
    )
    SettingsLinkRow(
        label = stringResource(R.string.course_reading_progress),
        icon = R.drawable.ic_learn_trend,
        onClick = actions.onReadingProgress,
    )
    AwnChoiceRow(
        label = stringResource(R.string.course_session_length),
        options = LearnSettings.NEW_WORD_CHOICES,
        selected = state.newWordsPerDay,
        optionLabel = { formatCount(it) },
        onSelect = actions.onNewWordsPerDay,
    )
    LessonLanguageSettingsRow()
    SettingsLinkRow(
        label = stringResource(R.string.course_change_choices),
        onClick = actions.onChangeChoices,
    )
    SettingsLinkRow(label = stringResource(R.string.course_sources), onClick = actions.onSources)
}
