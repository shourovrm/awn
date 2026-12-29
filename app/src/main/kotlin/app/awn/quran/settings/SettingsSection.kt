package app.awn.quran.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.awn.quran.R
import app.awn.quran.core.ui.R as UiR
import app.awn.quran.core.ui.components.AwnChoiceDialog
import app.awn.quran.core.ui.components.AwnIconButton
import app.awn.quran.core.ui.components.AwnSearchTopBar
import app.awn.quran.core.ui.components.AwnTopBar
import app.awn.quran.core.ui.components.SettingRowKeys
import app.awn.quran.core.ui.components.SettingsGroupHeading
import app.awn.quran.core.ui.components.SettingsLinkRow
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnField
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.language.AppLanguage

/** The pages of Settings, in the order they are listed. */
enum class SettingsSection(val route: String, @StringRes val label: Int) {
    QuranPage("settings/quran", R.string.settings_quran_page),
    Audio("settings/audio", R.string.settings_audio),
    Colours("settings/colours", R.string.settings_colours),
    ReciteHifz("settings/recite", R.string.settings_recite),
    Learn("settings/learn", R.string.settings_learn),
    Storage("settings/storage", R.string.settings_storage),
    Backup("settings/backup", R.string.settings_backup),
    About("settings/about", R.string.settings_about),
}

/** The headings of the hub and the pages under each. The Language row opens the App group. */
private val HUB_GROUPS: List<Pair<Int, List<SettingsSection>>> =
    listOf(
        R.string.settings_group_reading to
            listOf(SettingsSection.QuranPage, SettingsSection.Audio, SettingsSection.Colours),
        R.string.settings_group_practice to
            listOf(SettingsSection.ReciteHifz, SettingsSection.Learn),
        R.string.settings_group_app to
            listOf(
                SettingsSection.Storage,
                SettingsSection.Backup,
                SettingsSection.About,
            ),
    )

/**
 * Settings as grouped two-line rows: each page shows its current value under its name. The search
 * in the top bar filters every setting of every page; a result opens its page at that row. The
 * Language row is on the hub itself, so its search result opens the language choice here.
 * [summaries] gives the second line of each page; [onOpenRow] opens a page at a row.
 */
@Composable
fun SettingsHubScreen(
    summaries: Map<SettingsSection, String>,
    onBack: () -> Unit,
    onOpenSection: (SettingsSection) -> Unit,
    onOpenRow: (route: String, rowKey: String?) -> Unit,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.English,
    onLanguageChange: (AppLanguage) -> Unit = {},
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val entries = remember(locale) { buildSettingsSearchEntries(context) }
    var query by rememberSaveable { mutableStateOf("") }
    var isSearching by rememberSaveable { mutableStateOf(false) }
    var isLanguageDialogOpen by rememberSaveable { mutableStateOf(false) }
    val closeSearch = {
        query = ""
        isSearching = false
    }
    BackHandler(enabled = isSearching, onBack = closeSearch)

    AwnTheme(field = AwnField.Paper, barBehindStatusBar = true) {
        Column(modifier.fillMaxSize()) {
            HubTopBar(
                query = query,
                isSearching = isSearching,
                onQueryChange = { query = it },
                onOpenSearch = { isSearching = true },
                onCloseSearch = closeSearch,
                onBack = onBack,
            )
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AwnSpacing.screenMargin),
            ) {
                if (query.isBlank()) {
                    HubGroups(summaries, language, onOpenSection) { isLanguageDialogOpen = true }
                } else {
                    SearchResults(searchSettings(entries, query)) { route, rowKey ->
                        if (rowKey == SettingRowKeys.HUB_LANGUAGE) {
                            closeSearch()
                            isLanguageDialogOpen = true
                        } else {
                            onOpenRow(route, rowKey)
                        }
                    }
                }
            }
        }
    }
    if (isLanguageDialogOpen) {
        AwnChoiceDialog(
            title = stringResource(R.string.settings_language),
            options = AppLanguage.entries,
            selected = language,
            optionLabel = { stringResource(it.ownNameRes) },
            onSelect = {
                isLanguageDialogOpen = false
                onLanguageChange(it)
            },
            onDismiss = { isLanguageDialogOpen = false },
        )
    }
}

@Composable
private fun HubTopBar(
    query: String,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onBack: () -> Unit,
) {
    if (isSearching) {
        AwnSearchTopBar(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = stringResource(R.string.settings_search_placeholder),
            clearDescription = stringResource(R.string.settings_search_clear),
            backDescription = stringResource(R.string.navigate_back),
            onBack = onCloseSearch,
        )
    } else {
        AwnTopBar(
            title = stringResource(R.string.settings_title),
            onNavigateBack = onBack,
            backDescription = stringResource(R.string.navigate_back),
        ) {
            AwnIconButton(
                icon = UiR.drawable.ic_ui_search,
                contentDescription = stringResource(R.string.settings_search_placeholder),
                onClick = onOpenSearch,
            )
        }
    }
}

@Composable
private fun HubGroups(
    summaries: Map<SettingsSection, String>,
    language: AppLanguage,
    onOpenSection: (SettingsSection) -> Unit,
    onOpenLanguage: () -> Unit,
) {
    HUB_GROUPS.forEach { (heading, sections) ->
        SettingsGroupHeading(stringResource(heading))
        // Language is the one setting reachable straight from the hub, first in the App group.
        if (heading == R.string.settings_group_app) {
            SettingsLinkRow(
                label = stringResource(R.string.settings_language),
                value = stringResource(language.ownNameRes),
                onClick = onOpenLanguage,
                rowKey = SettingRowKeys.HUB_LANGUAGE,
            )
        }
        sections.forEach { section ->
            SettingsLinkRow(
                label = stringResource(section.label),
                value = summaries[section],
                onClick = { onOpenSection(section) },
            )
        }
    }
}

@Composable
private fun SearchResults(
    results: List<SettingsSearchEntry>,
    onOpenRow: (route: String, rowKey: String?) -> Unit,
) {
    if (results.isEmpty()) {
        Text(
            text = stringResource(R.string.settings_search_empty),
            style = AwnTypography.body,
            color = Awn.field.mutedContent,
            modifier = Modifier.padding(top = AwnSpacing.large),
        )
        return
    }
    Column(Modifier.padding(top = AwnSpacing.small)) {
        results.forEach { entry ->
            SettingsLinkRow(
                label = entry.label,
                value = entry.pageLabel,
                onClick = { onOpenRow(entry.route, entry.rowKey) },
            )
        }
    }
}
