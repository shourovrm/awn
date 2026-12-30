@file:Suppress("MatchingDeclarationName") // TopBarActions is the contract; the bar follows it.

package app.awn.quran.feature.read.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import app.awn.quran.core.data.TranslationId
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.components.hairlineBottom
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.ColourMode
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.read.R
import app.awn.quran.feature.read.ReadIconButton
import app.awn.quran.feature.read.settings.PageView
import app.awn.quran.feature.read.settings.TextLayer

/** What the top bar and its More sheet do. Each one is a single user action. */
@Suppress("LongParameterList") // One callback per button and sheet row.
internal class TopBarActions(
    val onBack: () -> Unit,
    val onBookmarkPage: () -> Unit,
    val onSwitchView: () -> Unit,
    val onOpenMore: () -> Unit,
    val onDismissPopup: () -> Unit,
    val onChooseColours: (ColourMode) -> Unit,
    val onTextSizeChange: (TextLayer, Int) -> Unit,
    val onMushafSizeChange: (Int) -> Unit,
    val onToggleLayer: (TextLayer) -> Unit,
    val onToggleTranslation: (TranslationId) -> Unit,
    val onToggleTafsir: (TranslationId) -> Unit,
    /** Opens the tafsir downloads: the Tafsir row, when none is on the phone. */
    val onOpenTafsirDownloads: () -> Unit,
    val onSearch: () -> Unit,
    val onGoToPage: () -> Unit,
    val onRotate: () -> Unit,
    val onSettings: () -> Unit,
    /** Opens the words of the page in the Learn tab; null hides the row. */
    val onWordsOnPage: (() -> Unit)? = null,
    /** Turns "Show my words" on or off; null hides the row. */
    val onToggleMyWords: (() -> Unit)? = null,
    /** Opens listen mode; null hides the row. */
    val onListenMode: (() -> Unit)? = null,
)

/** Two lines, so a large font size wraps the title instead of cutting it off. */
private const val TITLE_MAX_LINES = 2

/**
 * The bar at the top of the page: back, the surah with its page and juz, bookmark, the other view
 * and More. It has the colour of the page, floats over it and never changes its width.
 */
@Composable
internal fun QuranTopBar(
    state: QuranUiState,
    surahName: String,
    actions: TopBarActions,
    modifier: Modifier = Modifier,
) {
    val field = Awn.field
    Row(
        modifier =
            modifier.fillMaxWidth().background(field.background).hairlineBottom(field.hairline),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReadIconButton(
            iconRes = UiR.drawable.ic_ui_arrow_back,
            description = stringResource(R.string.bar_back),
            onClick = actions.onBack,
            tint = field.content,
        )
        TopBarTitle(state, surahName, Modifier.weight(1f))
        ReadIconButton(
            iconRes =
                if (state.isPageBookmarked) R.drawable.ic_read_bookmark_filled
                else R.drawable.ic_read_bookmark,
            description =
                stringResource(
                    if (state.isPageBookmarked) R.string.menu_remove_page_bookmark
                    else R.string.menu_bookmark_page,
                ),
            onClick = actions.onBookmarkPage,
            tint = field.content,
        )
        val otherView = state.settings.pageView.other()
        ReadIconButton(
            iconRes = viewIcon(otherView),
            description = stringResource(viewDescription(otherView)),
            onClick = actions.onSwitchView,
            tint = field.content,
        )
        ReadIconButton(
            iconRes = R.drawable.ic_read_more,
            description = stringResource(R.string.bar_more),
            onClick = actions.onOpenMore,
            tint = field.content,
        )
    }
}

@Composable
private fun TopBarTitle(state: QuranUiState, surahName: String, modifier: Modifier = Modifier) {
    val field = Awn.field
    Column(modifier) {
        Text(
            text = surahName,
            style = AwnTypography.bodyStrong,
            color = field.content,
            maxLines = TITLE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.bar_title_subtitle, state.currentPage, state.juz),
            style = AwnTypography.caption,
            color = field.mutedContent,
            maxLines = TITLE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun viewIcon(view: PageView): Int =
    when (view) {
        PageView.Mushaf -> R.drawable.ic_read_view_mushaf
        PageView.LineByLine -> R.drawable.ic_read_translate
    }

/** The button describes the view it switches to, not the one that is showing. */
private fun viewDescription(view: PageView): Int =
    when (view) {
        PageView.Mushaf -> R.string.bar_view_mushaf
        PageView.LineByLine -> R.string.bar_view_line_by_line
    }
