package app.awn.quran.index

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import app.awn.quran.R
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.components.AwnIconButton
import app.awn.quran.core.ui.components.AwnTabRow
import app.awn.quran.core.ui.components.AwnTopBar
import app.awn.quran.core.ui.theme.AwnField
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTheme
import kotlinx.coroutines.launch

const val SURAH_LIST_TAG = "surah-list"

// The list starts with the continue block and the tabs; the rows of the chosen tab follow them.
private const val TABS_ITEM = 1
private const val FIRST_ROW_ITEM = 2

/** What the buttons and rows of the Quran tab do. */
class QuranTabActions(
    val onSearch: () -> Unit,
    val onSettings: () -> Unit,
    /** Opens the Duas collection. */
    val onDuas: () -> Unit,
    val onTopic: (topicKey: String) -> Unit,
    /** Opens the Quran screen at [page]. */
    val onOpen: (page: Int, ayah: AyahRef?) -> Unit,
)

/** The four lists of the Quran tab. */
internal enum class HomeList(val labelResource: Int) {
    Surahs(R.string.index_tab_surahs),
    Juz(R.string.index_tab_juz),
    Topics(R.string.index_tab_topics),
    Saved(R.string.index_tab_saved),
}

/**
 * The Quran tab: where the user stopped, then one list with four tabs. The tabs stay on top while
 * the list scrolls, and a book button in the top bar takes the place of the scrolled-away block.
 * [topics] is null until the collections have been read.
 */
@Composable
fun QuranTabScreen(
    state: IndexState,
    topics: HomeTopics?,
    actions: QuranTabActions,
    onSortChange: (BookmarkSort) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val isContinueScrolledAway by remember {
        derivedStateOf { listState.firstVisibleItemIndex >= TABS_ITEM }
    }
    AwnTheme(field = AwnField.Paper, barBehindStatusBar = true) {
        Column(modifier.fillMaxSize()) {
            QuranTabTopBar(state.continueReading.takeIf { isContinueScrolledAway }, actions)
            val content = state.content
            val continueReading = state.continueReading
            if (content != null && continueReading != null) {
                HomeLists(
                    state,
                    content,
                    continueReading,
                    topics,
                    listState,
                    actions,
                    onSortChange,
                )
            }
        }
    }
}

/** Search and Settings, and before them the way back to the page when [reading] is given. */
@Composable
private fun QuranTabTopBar(reading: ContinueReading?, actions: QuranTabActions) {
    AwnTopBar(title = stringResource(R.string.tab_quran)) {
        if (reading != null) {
            AwnIconButton(
                icon = R.drawable.ic_app_menu_book,
                contentDescription = continueLabel(reading),
                onClick = { actions.onOpen(reading.page, null) },
            )
        }
        AwnIconButton(
            icon = UiR.drawable.ic_ui_search,
            contentDescription = stringResource(R.string.index_search),
            onClick = actions.onSearch,
        )
        AwnIconButton(
            icon = R.drawable.ic_app_settings,
            contentDescription = stringResource(R.string.index_settings),
            onClick = actions.onSettings,
        )
    }
}

@Composable
private fun HomeLists(
    state: IndexState,
    content: IndexContent,
    continueReading: ContinueReading,
    topics: HomeTopics?,
    listState: LazyListState,
    actions: QuranTabActions,
    onSortChange: (BookmarkSort) -> Unit,
) {
    var shownList by rememberSaveable { mutableStateOf(HomeList.Surahs) }
    val meanings = rememberSurahMeanings()
    val chapterNames =
        remember(content) {
            content.chapters.associate { it.number to it.nameSimple }
        }
    val scope = rememberCoroutineScope()
    val openPage = { page: Int -> actions.onOpen(page, null) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag(SURAH_LIST_TAG)) {
            item(key = "continue") {
                ContinueBlock(continueReading, onClick = { openPage(continueReading.page) })
            }
            stickyHeader(key = "tabs") {
                AwnTabRow(
                    tabs = HomeList.entries,
                    selected = shownList,
                    label = { stringResource(it.labelResource) },
                    onSelect = { list ->
                        shownList = list
                        // Another list starts at its top, with the tabs where they are now.
                        if (listState.firstVisibleItemIndex >= TABS_ITEM) {
                            scope.launch { listState.scrollToItem(TABS_ITEM) }
                        }
                    },
                )
            }
            when (shownList) {
                HomeList.Surahs ->
                    indexRows(content.surahRows, meanings, state.showSurahNameMeaning, openPage)
                HomeList.Juz ->
                    indexRows(content.juzRows, meanings, state.showSurahNameMeaning, openPage)
                HomeList.Topics ->
                    if (topics != null) topicRows(topics, actions.onDuas, actions.onTopic)
                HomeList.Saved -> savedRows(state, chapterNames, onSortChange, actions.onOpen)
            }
        }
        if (shownList == HomeList.Surahs) {
            SurahScrollHandle(
                content.surahRows,
                listState,
                Modifier.align(Alignment.TopEnd).padding(top = AwnSpacing.touchTarget),
            )
        }
    }
}

private fun LazyListScope.indexRows(
    rows: List<IndexRow>,
    meanings: SurahMeanings,
    showMeaning: Boolean,
    onOpen: (page: Int) -> Unit,
) {
    items(rows, key = { rowKey(it) }) { row ->
        IndexRowItem(row, meanings, showMeaning, onOpen)
    }
}

/** The juz handle under the pinned tabs; the list jumps to the juz it is dragged to. */
@Composable
private fun SurahScrollHandle(rows: List<IndexRow>, listState: LazyListState, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val tabsHeight = with(LocalDensity.current) { AwnSpacing.touchTarget.roundToPx() }
    val currentJuz by
        remember(rows) {
            derivedStateOf {
                JuzScroll.currentJuz(rows, listState.firstVisibleItemIndex - FIRST_ROW_ITEM) ?: 1
            }
        }
    JuzScrollHandle(
        currentJuz = currentJuz,
        isListScrolling = listState.isScrollInProgress,
        onJump = { juz ->
            val item = FIRST_ROW_ITEM + rowIndexOfJuz(rows, juz)
            // The pinned tabs cover the top of the list, so the row stops under them.
            scope.launch { listState.scrollToItem(item, scrollOffset = -tabsHeight) }
        },
        modifier = modifier,
    )
}

private fun rowKey(row: IndexRow): String =
    when (row) {
        is JuzHeading -> "heading-${row.juz}"
        is SurahRow -> "surah-${row.chapter.number}"
        is JuzStartRow -> "juz-${row.juz}"
    }
