package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.components.SettingsLinkRow
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.learn.LearnBar
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.LessonText
import app.awn.quran.feature.learn.course.PathState
import app.awn.quran.feature.learn.course.TrackUnit

/** A rule of the list; [afterSet] is the number of word sets met before it comes. */
internal data class GrammarRuleEntry(val unit: TrackUnit, val afterSet: Int?)

/** The rules under the names of their parts. Every rule opens, done or not. */
@Composable
internal fun GrammarRulesScreen(
    rules: List<GrammarRuleEntry>,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        LearnBar(
            title = trackName(LearnTrack.Grammar),
            startLinkLabel = stringResource(R.string.back),
            onStartLinkClick = onBack,
        )
        Column(
            modifier =
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = AwnSpacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
        ) {
            MutedLine(stringResource(R.string.grammar_rules_intro))
            rules.forEachIndexed { index, rule ->
                val part = rule.unit.part
                if (part != null && part.number != rules.getOrNull(index - 1)?.unit?.part?.number) {
                    GroupHeading(part.title)
                }
                RuleRow(rule, onClick = { onOpen(rule.unit.id) })
            }
        }
    }
}

@Composable
private fun RuleRow(rule: GrammarRuleEntry, onClick: () -> Unit) {
    SettingsLinkRow(
        label =
            stringResource(R.string.unit_numbered_title, rule.unit.number, rule.unit.title),
        onClick = onClick,
        trailing = { RuleState(rule) },
    )
}

@Composable
private fun RuleState(rule: GrammarRuleEntry) {
    if (rule.unit.state == PathState.Done) {
        Icon(
            painter = painterResource(UiR.drawable.ic_ui_check),
            contentDescription = stringResource(R.string.grammar_rule_done),
            tint = Awn.field.buttonFill,
            modifier = Modifier.size(AwnSpacing.iconSize),
        )
        return
    }
    rule.afterSet?.let {
        Text(
            text = stringResource(R.string.grammar_rule_after_set, it),
            style = AwnTypography.small,
            color = Awn.field.mutedContent,
        )
    }
}

/** The text of a rule, all on one scrolling page, and the way into its practice. */
@Composable
internal fun GrammarRuleScreen(
    text: LessonText,
    onPractise: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        LearnBar(
            title = text.title,
            startLinkLabel = stringResource(R.string.back),
            onStartLinkClick = onBack,
        )
        Column(
            modifier =
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = AwnSpacing.screenMargin)
                    .padding(bottom = AwnSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
        ) {
            text.readingScreens.forEach { screen ->
                if (screen.title != text.title) {
                    RichText(screen.title, style = AwnTypography.lead)
                }
                LessonBlocks(screen.blocks)
            }
            AwnButton(
                label = stringResource(R.string.grammar_rule_practise),
                onClick = onPractise,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
