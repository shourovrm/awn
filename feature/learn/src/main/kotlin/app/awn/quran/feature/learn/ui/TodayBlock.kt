package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.quranfont.QuranWordText
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.feature.learn.R

/** Today's words: how many, how long, the first new ones and the one button. */
@Composable
internal fun TodayBlock(state: HubState, actions: HubActions) {
    if (state.meanings != MeaningsState.Ready) {
        MeaningsCard(state.meanings, actions.onDownloadMeanings)
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = AwnSpacing.medium),
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        MutedLine(stringResource(R.string.course_today_done_heading))
        if (state.queue.isEmpty) {
            Text(
                text = stringResource(R.string.course_today_done),
                style = AwnTypography.title,
                color = Awn.field.content,
            )
            return@Column
        }
        val words = wordsSummary(state.queue)
        Text(
            text = words ?: stringResource(R.string.home_one_rule),
            style = AwnTypography.title,
            color = Awn.field.content,
        )
        val time = minutesText(state.minutes)
        val hasRuleBesideWords = words != null && state.queue.lessonId != null
        MutedLine(
            if (hasRuleBesideWords) stringResource(R.string.home_rule_and_minutes, time) else time,
        )
        AwnButton(
            label = stringResource(R.string.course_start),
            onClick = actions.onStart,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (state.newWordKeys.isNotEmpty()) {
        GroupHeading(stringResource(R.string.home_new_today))
        NewWordsRow(state.newWordKeys)
    }
}

@Composable
internal fun MeaningsCard(meanings: MeaningsState, onDownload: () -> Unit) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(AwnShapes.control)
                .background(todayCardColours().background)
                .padding(AwnSpacing.medium),
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        MeaningsNeeded(meanings, onDownload)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewWordsRow(keys: List<WordKey>) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AwnSpacing.large),
        ) {
            keys.forEach { key ->
                QuranWordText(
                    key = key,
                    style = AwnTypography.quran.copy(fontSize = AwnTypography.title.fontSize),
                )
            }
        }
    }
}
