package app.awn.quran.feature.listen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awn.quran.core.data.Reciter
import app.awn.quran.core.ui.components.AwnListBand
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.core.ui.theme.softFill

/** One entry of the sheet's list: a group heading or a reciter. */
private sealed interface SheetRow {
    data class Heading(val titleRes: Int) : SheetRow

    data class Entry(val reciter: Reciter) : SheetRow
}

/**
 * The reciter sheet: a search field, then "Downloaded for this page" (only when [page] is given),
 * "With downloads" and "All", with a tick on the current reciter. Choosing a reciter selects it and
 * closes the sheet. With [forWords] the same sheet lists the reciters that have word timings and
 * chooses the Word audio reciter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReciterSheet(
    feature: AudioFeature,
    page: Int?,
    onDismiss: () -> Unit,
    forWords: Boolean = false,
) {
    val viewModel: ReciterSheetViewModel = viewModel(factory = feature.viewModelFactory)
    LaunchedEffect(page, forWords) { viewModel.load(page, forWords) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val field = Awn.field
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // A half-open sheet takes one Back to shrink and a second one to close.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = field.barBackground,
        contentColor = field.onBar,
    ) {
        SearchField(state.query, viewModel::search)
        val rows = sheetRows(state.groups)
        LazyColumn {
            items(rows) { row ->
                when (row) {
                    is SheetRow.Heading ->
                        AwnListBand(
                            title = stringResource(row.titleRes),
                            modifier = Modifier.padding(top = AwnSpacing.small),
                        )
                    is SheetRow.Entry ->
                        ReciterEntry(
                            reciter = row.reciter,
                            isSelected = row.reciter.id == state.selectedId,
                            onClick = {
                                viewModel.select(row.reciter.id)
                                onDismiss()
                            },
                        )
                }
            }
        }
    }
}

private fun sheetRows(groups: ReciterGroups): List<SheetRow> = buildList {
    fun addGroup(titleRes: Int, reciters: List<Reciter>) {
        if (reciters.isEmpty()) return
        add(SheetRow.Heading(titleRes))
        reciters.forEach { add(SheetRow.Entry(it)) }
    }
    addGroup(R.string.reciter_group_page, groups.downloadedForPage)
    addGroup(R.string.reciter_group_downloads, groups.withDownloads)
    addGroup(R.string.reciter_group_all, groups.all)
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val field = Awn.field
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = AwnSpacing.screenMargin)
                .heightIn(min = AwnSpacing.touchTarget)
                .clip(AwnShapes.control)
                .background(field.softFill)
                .padding(horizontal = AwnSpacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ListenIcon(R.drawable.ic_listen_search, null)
        BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = AwnTypography.body.copy(color = field.content),
            cursorBrush = SolidColor(field.buttonFill),
            modifier = Modifier.weight(1f).padding(start = AwnSpacing.small),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.reciter_search),
                        style = AwnTypography.body,
                        color = field.mutedContent,
                    )
                }
                inner()
            },
        )
    }
}

@Composable
private fun ReciterEntry(reciter: Reciter, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = AwnSpacing.settingsRowShort)
                .clickable(role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = AwnSpacing.screenMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = reciter.name,
            style = if (isSelected) AwnTypography.bodyStrong else AwnTypography.body,
            modifier = Modifier.weight(1f),
        )
        if (isSelected) {
            ListenIcon(
                icon = R.drawable.ic_listen_check,
                description = stringResource(R.string.reciter_current),
                tint = Awn.field.buttonFill,
            )
        }
    }
}
