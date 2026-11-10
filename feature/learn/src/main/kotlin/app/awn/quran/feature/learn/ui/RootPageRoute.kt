package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.core.ui.theme.softFill
import app.awn.quran.feature.learn.LearnBar
import app.awn.quran.feature.learn.LearnRouteContent
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.words.RootPage
import app.awn.quran.feature.learn.words.RootPageRow
import app.awn.quran.feature.learn.words.RootWordChip
import app.awn.quran.feature.learn.words.rootPageOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The root page: the letters of one Arabic root, how many Quran words it has, and every dictionary
 * word of it, most frequent first. Its Learn button queues the words the user has not met. Back
 * goes to the route it was opened from, or to the Quran page when it was opened from there.
 */
@Composable
internal fun RootPageRoute(
    route: LearnRoute.RootPage,
    context: CourseScreenContext,
    content: LearnRouteContent,
    modifier: Modifier,
) {
    val lookups = context.runtime.lookups
    val snapshot = context.snapshot
    val page by
        produceState<RootPage?>(null, route.root, snapshot) {
            val words = context.runtime.roots.wordsOfRoot(route.root.id)
            value =
                withContext(Dispatchers.Default) {
                    rootPageOf(
                        route.root,
                        words,
                        lookups.frequency,
                        snapshot.wordCards,
                        lookups.infoSource,
                    )
                }
        }
    val shown = page ?: return
    val onBackToQuran = content.onBackToQuran
    RootPageScreen(
        page = shown,
        onOpenWord = { rank -> context.onRouteChange(LearnRoute.WordPage(rank, route)) },
        onLearnNew = {
            context.scope.launch {
                shown.newRanks.forEach { context.services.courseRepository.queueWord(it) }
            }
        },
        onBack = {
            if (route.from == null && onBackToQuran != null) {
                onBackToQuran()
            } else {
                context.onRouteChange(learnBackFrom(route) ?: LearnRoute.Hub)
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun RootPageScreen(
    page: RootPage,
    onOpenWord: (Int) -> Unit,
    onLearnNew: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        LearnBar(
            title = stringResource(R.string.root_title),
            startLinkLabel = stringResource(R.string.back),
            onStartLinkClick = onBack,
        )
        BodyWithBottom(
            bottom = {
                if (page.newRanks.isNotEmpty()) {
                    AwnButton(
                        label =
                            pluralStringResource(
                                R.plurals.root_learn_new,
                                page.newRanks.size,
                                page.newRanks.size,
                            ),
                        onClick = onLearnNew,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        ) {
            RootHeader(page)
            page.rows.forEach { row -> RootWordRow(row, onClick = { onOpenWord(row.rank) }) }
        }
    }
}

@Composable
private fun RootHeader(page: RootPage) {
    ArabicText(
        text = page.root.letters,
        size = AwnTypography.poster.fontSize,
        color = Awn.field.content,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text =
            pluralStringResource(
                R.plurals.root_quran_words,
                page.root.quranWordCount,
                page.root.quranWordCount,
            ),
        style = AwnTypography.bodyStrong,
        color = Awn.field.content,
    )
    Text(
        text = stringResource(R.string.root_known_count, page.knownCount, page.rows.size),
        style = AwnTypography.body,
        color = Awn.field.content,
    )
}

/**
 * One dictionary word of the root: its meaning, its state and count, and the word drawn by its key.
 */
@Composable
private fun RootWordRow(row: RootPageRow, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = AwnSpacing.settingsRowTall)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = AwnSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
        ) {
            row.meaning?.let {
                Text(text = it, style = AwnTypography.body, color = Awn.field.content)
            }
            ChipLabel(row.chip)
            Text(
                text =
                    pluralStringResource(
                        R.plurals.word_appears_times,
                        row.occurrences,
                        row.occurrences,
                    ),
                style = AwnTypography.small,
                color = Awn.field.mutedContent,
            )
        }
        ArabicWord(
            key = row.sample,
            style = AwnTypography.lead,
            modifier = Modifier.width(AwnSpacing.giant * 2),
        )
    }
}

@Composable
private fun ChipLabel(chip: RootWordChip) {
    Text(
        text = stringResource(chipLabelRes(chip)),
        style = AwnTypography.small,
        color = Awn.field.content,
        modifier =
            Modifier.background(Awn.field.softFill, AwnShapes.control)
                .padding(horizontal = AwnSpacing.small),
    )
}

private fun chipLabelRes(chip: RootWordChip): Int =
    when (chip) {
        RootWordChip.New -> R.string.root_chip_new
        RootWordChip.Learning -> R.string.word_state_learning
        RootWordChip.Known -> R.string.word_state_known
        RootWordChip.Weak -> R.string.word_state_weak
    }
