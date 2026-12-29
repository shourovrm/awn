package app.awn.quran.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import app.awn.quran.R
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.search.SearchSource
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.components.AwnIconButton
import app.awn.quran.core.ui.components.AwnListBand
import app.awn.quran.core.ui.components.AwnListRow
import app.awn.quran.core.ui.components.hairlineBottom
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnField
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.core.ui.theme.searchMatchFill
import app.awn.quran.index.pageNumber

private const val MAX_RESULT_LINES = 3

// Arabic lines are 2.2 times the font size tall to leave room for the marks, so a block of 0.7 of
// the line is about the height of the letters with their marks; Latin lines are 1.5 times.
private const val ARABIC_BLOCK_HEIGHT = 0.7f
private const val LATIN_BLOCK_HEIGHT = 0.85f

/** One search field over the Arabic and the installed translations, with the matches marked. */
@Composable
fun SearchScreen(
    typedQuery: String,
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onOpen: (page: Int, ayah: AyahRef?) -> Unit,
    onOpenSurah: (surah: Int) -> Unit,
    onOpenRoot: (root: WordRoot, page: Int) -> Unit,
    voice: VoiceSearchSlot,
    modifier: Modifier = Modifier,
) {
    val isVoiceOpen = voice.state.phase != VoicePhase.Off
    BackHandler(enabled = isVoiceOpen, onBack = voice.actions.onClose)
    AwnTheme(field = AwnField.Paper, barBehindStatusBar = true) {
        Column(modifier.fillMaxSize()) {
            val keyboard = LocalSoftwareKeyboardController.current
            SearchBar(
                query = typedQuery,
                onQueryChange = { text ->
                    if (isVoiceOpen) voice.actions.onClose()
                    onQueryChange(text)
                },
                onBack = onBack,
            )
            if (isVoiceOpen) {
                VoiceSearchPanel(voice.state, voice.speechModel, voice.actions, onOpen)
                return@Column
            }
            if (typedQuery.isBlank()) {
                SearchStart(
                    onVoice = {
                        keyboard?.hide()
                        voice.onOpen()
                    },
                )
                return@Column
            }
            // Rows for an older query wait until the text has settled, so they never mismatch it.
            val shown = state.takeIf { it.query == typedQuery } ?: return@Column
            SearchResultsList(shown, onOpen, onOpenSurah, onOpenRoot)
        }
    }
}

/** Voice search's state and actions, handed through the search screen to its panel. */
class VoiceSearchSlot(
    val state: VoiceSearchUiState,
    val speechModel: SpeechModelOffer,
    val actions: VoiceSearchActions,
    val onOpen: () -> Unit,
)

/** Before anything is typed: the way to search by reciting, and what can be typed. */
@Composable
private fun SearchStart(onVoice: () -> Unit) {
    val field = Awn.field
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = AwnSpacing.settingsRowTall)
                .clickable(role = Role.Button, onClick = onVoice)
                .padding(horizontal = AwnSpacing.screenMargin),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_app_mic),
            contentDescription = null,
            tint = field.buttonFill,
            modifier = Modifier.size(AwnSpacing.iconSize),
        )
        Text(
            text = stringResource(R.string.search_voice_start),
            style = AwnTypography.body,
            color = field.buttonFill,
        )
    }
    Text(
        text = stringResource(R.string.search_examples),
        style = AwnTypography.small,
        color = field.mutedContent,
        modifier = Modifier.padding(horizontal = AwnSpacing.screenMargin),
    )
}

/** The place, root, surahs and ayahs of [shown], or the no-match line. */
@Composable
private fun SearchResultsList(
    shown: SearchUiState,
    onOpen: (page: Int, ayah: AyahRef?) -> Unit,
    onOpenSurah: (surah: Int) -> Unit,
    onOpenRoot: (root: WordRoot, page: Int) -> Unit,
) {
    val rows = shown.rows ?: return
    val hasNoMatch =
        rows.isEmpty() && shown.surahs.isEmpty() && shown.root == null && shown.place == null
    if (hasNoMatch) {
        Text(
            text = stringResource(R.string.search_voice_no_match),
            style = AwnTypography.body,
            color = Awn.field.mutedContent,
            modifier = Modifier.padding(AwnSpacing.screenMargin),
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        shown.place?.let { place ->
            item { PlaceRow(place) { onOpen(place.page, place.ayah) } }
        }
        shown.root?.let { root ->
            item { RootResultRow(root) { onOpenRoot(root.root, root.page) } }
        }
        items(shown.surahs) { chapter ->
            AwnListRow(
                number = chapter.number,
                title = chapter.nameSimple,
                onClick = { onOpenSurah(chapter.number) },
            )
        }
        if (rows.isNotEmpty()) item { ResultCount(shown, rows.size) }
        items(rows) { row -> ResultRow(row) { onOpen(row.page, row.hit.ayah) } }
    }
}

@Composable
private fun PlaceRow(place: SearchPlace, onClick: () -> Unit) {
    val pageLabel = stringResource(R.string.index_page, pageNumber(place.page))
    val ayah = place.ayah
    if (ayah == null) {
        AwnListRow(title = pageLabel, detail = place.surahName, onClick = onClick)
    } else {
        AwnListRow(
            title = ayahReference(place.surahName, ayah),
            end = pageLabel,
            onClick = onClick,
        )
    }
}

/** How many ayahs matched, or that they are close matches only, and how many are listed. */
@Composable
private fun ResultCount(shown: SearchUiState, shownRowCount: Int) {
    AwnListBand(
        title =
            if (shown.isCloseMatch) {
                stringResource(R.string.search_close_matches)
            } else {
                pluralStringResource(
                    R.plurals.search_result_count,
                    shown.matchCount,
                    shown.matchCount,
                )
            },
        end =
            if (shown.matchCount > shownRowCount) {
                stringResource(R.string.search_showing_first, shownRowCount)
            } else {
                null
            },
    )
}

@Composable
private fun ayahReference(surahName: String, ayah: AyahRef): String =
    stringResource(R.string.index_ayah_reference, surahName, ayah.surah, ayah.ayah)

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
) {
    val field = Awn.field
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .hairlineBottom(field.hairline)
                .windowInsetsPadding(WindowInsets.statusBars)
                .heightIn(min = AwnSpacing.topBarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AwnIconButton(
            icon = UiR.drawable.ic_ui_arrow_back,
            contentDescription = stringResource(R.string.navigate_back),
            onClick = onBack,
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle =
                AwnTypography.body.copy(
                    color = field.content,
                    textDirection = TextDirection.Content,
                ),
            cursorBrush = SolidColor(field.buttonFill),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            decorationBox = { innerTextField ->
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_hint),
                        style = AwnTypography.body,
                        color = field.mutedContent,
                    )
                }
                innerTextField()
            },
        )
        if (query.isNotEmpty()) {
            AwnIconButton(
                icon = UiR.drawable.ic_ui_close,
                contentDescription = stringResource(R.string.search_clear),
                onClick = { onQueryChange("") },
            )
        }
    }
}

@Composable
internal fun ResultRow(row: SearchRow, onClick: () -> Unit) {
    val field = Awn.field
    val isArabic = row.hit.source == SearchSource.Arabic
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = AwnSpacing.huge)
                .clickable(role = Role.Button, onClick = onClick)
                .hairlineBottom(field.hairline)
                .padding(horizontal = AwnSpacing.screenMargin, vertical = AwnSpacing.medium),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium)) {
            Text(
                text = ayahReference(row.surahName, row.hit.ayah),
                style = AwnTypography.small,
                color = field.mutedContent,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = pageNumber(row.page),
                style = AwnTypography.small,
                color = field.mutedContent,
            )
        }
        MatchHighlightedText(
            text = row.hit.text,
            matches = row.hit.matches,
            blockColor = field.searchMatchFill,
            blockHeightFraction = if (isArabic) ARABIC_BLOCK_HEIGHT else LATIN_BLOCK_HEIGHT,
            style =
                if (isArabic) {
                    AwnTypography.searchResultArabic.copy(textDirection = TextDirection.Rtl)
                } else {
                    AwnTypography.searchResultTranslation
                },
            color = field.content,
            maxLines = MAX_RESULT_LINES,
        )
    }
}
