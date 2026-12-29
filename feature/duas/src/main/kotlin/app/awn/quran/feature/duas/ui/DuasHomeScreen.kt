@file:Suppress("MatchingDeclarationName") // DuasHomeActions is the contract; the screen follows it.

package app.awn.quran.feature.duas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.components.AwnIconButton
import app.awn.quran.core.ui.components.AwnListBand
import app.awn.quran.core.ui.components.AwnListRow
import app.awn.quran.core.ui.components.AwnScrollingTabRow
import app.awn.quran.core.ui.components.AwnSearchTopBar
import app.awn.quran.core.ui.components.AwnTopBar
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.duas.R
import app.awn.quran.feature.duas.content.Dua
import app.awn.quran.feature.duas.state.DuaGroupRow
import app.awn.quran.feature.duas.state.DuasFilter
import app.awn.quran.feature.duas.state.DuasState
import app.awn.quran.feature.duas.state.groupRows
import app.awn.quran.feature.duas.state.inLanguage
import app.awn.quran.feature.duas.state.starterDuas
import java.text.NumberFormat

/** What the buttons of the Duas home do. */
internal class DuasHomeActions(
    val onBack: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onFilterChange: (DuasFilter) -> Unit,
    val onOpenStarters: () -> Unit,
    val onOpenGroup: (groupKey: String) -> Unit,
    val onOpenResult: (Dua) -> Unit,
)

/** The first Duas screen: the filters as tabs, the ten starters and the groups, or a search. */
@Composable
internal fun DuasHomeScreen(
    state: DuasState,
    language: String,
    actions: DuasHomeActions,
    modifier: Modifier = Modifier,
) {
    // A search that opened a dua is still there on the way back.
    var isSearching by rememberSaveable { mutableStateOf(state.query.isNotEmpty()) }
    val closeSearch = {
        actions.onQueryChange("")
        isSearching = false
    }
    BackHandler(enabled = isSearching, onBack = closeSearch)
    Column(modifier.fillMaxSize()) {
        if (isSearching) {
            AwnSearchTopBar(
                query = state.query,
                onQueryChange = actions.onQueryChange,
                placeholder = stringResource(R.string.duas_search_hint),
                clearDescription = stringResource(R.string.duas_search_clear),
                backDescription = stringResource(R.string.duas_back),
                onBack = closeSearch,
            )
        } else {
            AwnTopBar(
                title = stringResource(R.string.duas_title),
                onNavigateBack = actions.onBack,
                backDescription = stringResource(R.string.duas_back),
            ) {
                AwnIconButton(
                    icon = UiR.drawable.ic_ui_search,
                    contentDescription = stringResource(R.string.duas_search_hint),
                    onClick = { isSearching = true },
                    tint = Awn.field.content,
                )
            }
        }
        AwnScrollingTabRow(
            tabs = DuasFilter.entries,
            selected = state.filter,
            label = { stringResource(it.labelResource) },
            onSelect = actions.onFilterChange,
        )
        LazyColumn(Modifier.fillMaxSize()) {
            if (state.query.isBlank()) {
                browseItems(state, language, actions)
            } else {
                searchItems(state, actions)
            }
        }
    }
}

private fun LazyListScope.browseItems(
    state: DuasState,
    language: String,
    actions: DuasHomeActions,
) {
    val catalogue = state.catalogue ?: return
    val starters = starterDuas(catalogue, state.filter, state.progress)
    val rows = groupRows(catalogue, state.filter, state.progress)
    if (rows.isEmpty()) {
        item(key = "empty") {
            Text(
                text = stringResource(R.string.duas_list_empty),
                style = AwnTypography.body,
                color = Awn.field.mutedContent,
                modifier = Modifier.padding(AwnSpacing.screenMargin),
            )
        }
        return
    }
    if (starters.isNotEmpty()) {
        item(key = "starters") {
            AwnListRow(
                title = stringResource(R.string.duas_starters_title),
                detail = stringResource(R.string.duas_starters_detail),
                onClick = actions.onOpenStarters,
            )
        }
    }
    item(key = "groups-heading") { AwnListBand(stringResource(R.string.duas_groups_heading)) }
    items(rows.size, key = { "group-${rows[it].group.key}" }) { index ->
        GroupRow(rows[index], language, actions.onOpenGroup)
    }
}

@Composable
private fun GroupRow(row: DuaGroupRow, language: String, onOpenGroup: (String) -> Unit) {
    AwnListRow(
        title = row.group.name.inLanguage(language),
        detail =
            if (row.learnedCount > 0) {
                pluralStringResource(
                    R.plurals.duas_group_learned,
                    row.learnedCount,
                    row.learnedCount,
                )
            } else {
                null
            },
        end = NumberFormat.getIntegerInstance().format(row.duaCount),
        onClick = { onOpenGroup(row.group.key) },
    )
}

private fun LazyListScope.searchItems(state: DuasState, actions: DuasHomeActions) {
    // The cards are still being read until they are all there; a search has nothing to say yet.
    if (state.cards.isEmpty()) return
    val results = state.searchHits.mapNotNull { hit -> state.cards[hit.dua.id] }
    if (results.isEmpty()) {
        item(key = "no-results") { DuaSearchEmpty() }
        return
    }
    item(key = "results-heading") {
        AwnListBand(pluralStringResource(R.plurals.duas_count, results.size, results.size))
    }
    items(results.size, key = { "result-${results[it].dua.id}" }) { index ->
        DuaSearchResultRow(
            card = results[index],
            query = state.query,
            onClick = actions.onOpenResult,
        )
    }
}
