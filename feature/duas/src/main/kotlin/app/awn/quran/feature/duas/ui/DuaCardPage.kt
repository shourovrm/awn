package app.awn.quran.feature.duas.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.duas.R
import app.awn.quran.feature.duas.card.DuaCardData
import app.awn.quran.feature.duas.card.DuaWordTile
import app.awn.quran.feature.duas.data.CardLayers
import app.awn.quran.feature.read.settings.ReadSettings

/** What decides how one card looks. */
internal class CardPageState(
    val showDuaOnly: Boolean,
    /** True while reciting with the words hidden, when the translation would give them away. */
    val isTranslationHidden: Boolean,
    val highlights: CardHighlights,
    val layers: CardLayers = CardLayers(),
)

/** What the controls on a card do. */
internal class CardPageActions(
    val onToggleDuaOnly: () -> Unit,
    val onOpenMushaf: () -> Unit,
    val onWordTap: WordTapHandler,
    val onFlaggedWordClick: (WordKey) -> Unit,
)

/** One page of the pager: the dua, its translation, where it is in the Quran, and the links. */
@Composable
internal fun DuaCardPage(
    card: DuaCardData?,
    wordTiles: List<DuaWordTile>,
    state: CardPageState,
    lineView: LineViewResources?,
    actions: CardPageActions,
    modifier: Modifier = Modifier,
) {
    // The texts are read in the background; the card shows nothing until they are there.
    if (card == null) return
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AwnSpacing.screenMargin, vertical = AwnSpacing.large),
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        if (lineView != null) {
            DuaLineView(
                card = card,
                wordTiles = wordTiles,
                showDuaOnly = state.showDuaOnly,
                highlights = state.highlights,
                settings = lineSettingsOf(lineView.settings, state),
                resources = lineView,
                onWordTap = { ayah, word, bounds ->
                    // A word recited badly opens its review; any other word opens its card.
                    if (word.key in state.highlights.flaggedWords) {
                        actions.onFlaggedWordClick(word.key)
                    } else {
                        actions.onWordTap(ayah, word, bounds)
                    }
                },
            )
        }
        if (state.layers.showTranslation) {
            val translationShown = translationShownOf(card, wordTiles, state.showDuaOnly)
            CardTranslation(translationShown, state.isTranslationHidden)
        }
        Text(
            text = card.reference,
            style = AwnTypography.small,
            color = Awn.field.mutedContent,
        )
        CardLinks(card, state, actions)
    }
}

/**
 * The user's Mushaf settings with this card's layers on top. While reciting with the words hidden,
 * the meanings and the sound would give the words away, so they stay off as the translation does.
 */
private fun lineSettingsOf(mushafSettings: ReadSettings, state: CardPageState): ReadSettings =
    mushafSettings.copy(
        showArabic = true,
        showWordByWord = state.layers.showWordByWord && !state.isTranslationHidden,
        showTransliteration = state.layers.showTransliteration && !state.isTranslationHidden,
    )

@Composable
private fun CardTranslation(translation: String?, isHidden: Boolean) {
    val field = Awn.field
    when {
        isHidden ->
            Text(
                text = stringResource(R.string.duas_translation_hidden),
                style = AwnTypography.small,
                color = field.mutedContent,
            )
        translation != null ->
            Text(text = translation, style = AwnTypography.body, color = field.content)
    }
}

@Composable
private fun CardLinks(card: DuaCardData, state: CardPageState, actions: CardPageActions) {
    Column {
        if (card.hasWordsOutsideDua) {
            CardLink(
                label =
                    if (state.showDuaOnly) R.string.duas_show_whole_ayah
                    else R.string.duas_show_dua_only,
                onClick = actions.onToggleDuaOnly,
            )
        }
        CardLink(label = R.string.duas_open_mushaf, onClick = actions.onOpenMushaf)
    }
}

@Composable
private fun CardLink(@StringRes label: Int, onClick: () -> Unit) {
    Text(
        text = stringResource(label),
        style = AwnTypography.bodyStrong,
        color = Awn.field.buttonFill,
        modifier =
            Modifier.heightIn(min = AwnSpacing.touchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .wrapContentHeight(Alignment.CenterVertically),
    )
}
