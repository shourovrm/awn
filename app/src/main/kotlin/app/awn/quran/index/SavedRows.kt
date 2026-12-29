package app.awn.quran.index

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.awn.quran.R
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.ui.components.AwnChoiceDialog
import app.awn.quran.core.ui.components.AwnListBand
import app.awn.quran.core.ui.components.AwnListRow
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent

/** The Saved tab: the pages opened last, then the user's bookmarks. */
internal fun LazyListScope.savedRows(
    state: IndexState,
    chapterNames: Map<Int, String>,
    onSortChange: (BookmarkSort) -> Unit,
    onOpen: (page: Int, ayah: AyahRef?) -> Unit,
) {
    if (state.recentPages.isNotEmpty()) {
        item(key = "recent-title") { AwnListBand(stringResource(R.string.index_recent_pages)) }
    }
    items(state.recentPages.size, key = { "recent-$it" }) { index ->
        val recent = state.recentPages[index]
        AwnListRow(
            title = chapterNames[recent.surah].orEmpty(),
            end = pageLabel(recent.page),
            onClick = { onOpen(recent.page, null) },
        )
    }
    item(key = "bookmarks-title") { BookmarksBand(state.sort, onSortChange) }
    if (state.bookmarks.isEmpty()) {
        item(key = "bookmarks-empty") {
            Text(
                text = stringResource(R.string.index_bookmarks_empty),
                style = AwnTypography.body,
                color = Awn.field.mutedContent,
                modifier = Modifier.padding(AwnSpacing.screenMargin),
            )
        }
    }
    items(state.bookmarks.size, key = { "bookmark-$it" }) { index ->
        BookmarkRow(state.bookmarks[index], chapterNames, onOpen)
    }
}

/** The heading of the bookmarks; a tap opens the choice of their order. */
@Composable
private fun BookmarksBand(sort: BookmarkSort, onSortChange: (BookmarkSort) -> Unit) {
    var isSortDialogOpen by remember { mutableStateOf(false) }
    AwnListBand(
        title = stringResource(R.string.index_tab_bookmarks),
        end = sortLabel(sort),
        modifier =
            Modifier.heightIn(min = AwnSpacing.touchTarget)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.index_sort),
                    onClick = { isSortDialogOpen = true },
                ),
    )
    if (isSortDialogOpen) {
        AwnChoiceDialog(
            title = stringResource(R.string.index_sort),
            options = BookmarkSort.entries,
            selected = sort,
            optionLabel = { sortLabel(it) },
            onSelect = {
                onSortChange(it)
                isSortDialogOpen = false
            },
            onDismiss = { isSortDialogOpen = false },
        )
    }
}

@Composable
private fun sortLabel(sort: BookmarkSort): String =
    stringResource(
        when (sort) {
            BookmarkSort.Date -> R.string.index_sort_date
            BookmarkSort.Position -> R.string.index_sort_position
        },
    )

@Composable
private fun BookmarkRow(
    entry: BookmarkEntry,
    chapterNames: Map<Int, String>,
    onOpen: (page: Int, ayah: AyahRef?) -> Unit,
) {
    when (entry) {
        is BookmarkEntry.PageMark ->
            AwnListRow(
                title = chapterNames[entry.surah].orEmpty(),
                detail = stringResource(R.string.index_whole_page),
                end = pageNumber(entry.page),
                onClick = { onOpen(entry.page, null) },
            )
        is BookmarkEntry.AyahMark ->
            AwnListRow(
                title =
                    stringResource(
                        R.string.index_ayah_reference,
                        chapterNames[entry.ayah.surah].orEmpty(),
                        entry.ayah.surah,
                        entry.ayah.ayah,
                    ),
                detail = entry.translation,
                end = pageNumber(entry.page),
                onClick = { onOpen(entry.page, entry.ayah) },
            )
    }
}

@Composable
private fun pageLabel(page: Int): String = stringResource(R.string.index_page, pageNumber(page))
