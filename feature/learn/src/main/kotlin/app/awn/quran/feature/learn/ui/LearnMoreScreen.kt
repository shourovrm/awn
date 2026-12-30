package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.components.AwnChoiceRow
import app.awn.quran.core.ui.components.SettingsLinkRow
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.softFill
import app.awn.quran.feature.learn.LearnBar
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.formatCount
import app.awn.quran.feature.learn.progress.LearnSettings
import app.awn.quran.feature.learn.settings.LessonLanguageSettingsRow
import kotlin.math.roundToInt

private const val PERCENT = 100

/** What the home page leaves out: the figures, practice on demand and the course settings. */
@Composable
internal fun LearnMoreScreen(
    state: HubState,
    actions: HubActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        LearnBar(
            title = stringResource(R.string.home_more),
            startLinkLabel = stringResource(R.string.back),
            onStartLinkClick = onBack,
        )
        Column(
            modifier =
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = AwnSpacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
        ) {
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
            MoreRows(state, actions)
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
    SettingsLinkRow(
        label = stringResource(R.string.start_again_title),
        value = stringResource(R.string.start_again_more_detail),
        onClick = actions.onStartAgain,
    )
}
