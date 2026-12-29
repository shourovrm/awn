package app.awn.quran.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.awn.quran.R
import app.awn.quran.core.data.CatalogueGroup
import app.awn.quran.core.data.downloads.CatalogueState
import app.awn.quran.core.data.models.SpeechModelStore
import app.awn.quran.core.ui.components.SettingRowKeys
import app.awn.quran.core.ui.components.SettingsLinkRow
import app.awn.quran.core.ui.components.searchTarget
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.feature.read.settings.CatalogueViewModel
import app.awn.quran.feature.read.settings.PackListKind
import app.awn.quran.feature.read.settings.SpeechModelRow

/**
 * What the phone holds: the space all downloads use, then one row per kind of download. The Mushaf
 * row opens the Mushaf chooser ([onOpenMushaf]), the list rows open their list ([onOpenList]),
 * Reciters opens the audio manager directly ([onOpenReciters]), and the last row is the download
 * the recitation checker needs. [audioBytes] is the space the audio of all reciters uses;
 * [onSpeechModelRemoved] runs after the user removes [speechModel].
 */
@Composable
fun StoragePage(
    viewModel: CatalogueViewModel,
    audioBytes: Long,
    onOpenMushaf: () -> Unit,
    onOpenList: (PackListKind) -> Unit,
    onOpenReciters: () -> Unit,
    speechModel: SpeechModelStore,
    onSpeechModelRemoved: () -> Unit,
    onBack: () -> Unit,
    targetRow: String? = null,
) {
    val catalogue by viewModel.state.collectAsStateWithLifecycle()
    SettingsPage(
        title = stringResource(R.string.settings_storage),
        onBack = onBack,
        targetRow = targetRow,
    ) {
        SpaceUsed(catalogue.spaceUsedBytes + audioBytes)
        StorageLinkRow(
            R.string.storage_mushaf,
            CatalogueGroup.PageType,
            SettingRowKeys.STORAGE_MUSHAF,
            catalogue,
            onOpenMushaf,
        )
        PackListLinkRows(catalogue, onOpenList)
        SettingsLinkRow(
            label = stringResource(R.string.storage_reciters),
            onClick = onOpenReciters,
            rowKey = SettingRowKeys.STORAGE_RECITERS,
            trailing = { RowSize(audioBytes) },
        )
        SpeechModelRow(
            store = speechModel,
            onRemoved = onSpeechModelRemoved,
            modifier = Modifier.searchTarget(SettingRowKeys.STORAGE_RECITATION_CHECKER),
        )
    }
}

/** The space all downloads use, as the one large figure of the page. */
@Composable
private fun SpaceUsed(bytes: Long) {
    Row(
        Modifier.fillMaxWidth()
            .searchTarget(SettingRowKeys.STORAGE_SPACE_USED)
            .padding(vertical = AwnSpacing.medium),
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        Text(
            text = Formatter.formatShortFileSize(LocalContext.current, bytes),
            style = AwnTypography.lead,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = stringResource(R.string.storage_on_this_phone),
            style = AwnTypography.body,
            color = Awn.field.mutedContent,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/** The muted size at the end of a row; nothing for a kind that takes no space. */
@Composable
private fun RowSize(bytes: Long) {
    if (bytes == 0L) return
    Text(
        text = Formatter.formatShortFileSize(LocalContext.current, bytes),
        style = AwnTypography.small,
        color = Awn.field.mutedContent,
    )
}

/**
 * A row that opens the page for [group], saying how many of its entries are on the phone and their
 * size.
 */
@Composable
private fun StorageLinkRow(
    label: Int,
    group: CatalogueGroup,
    rowKey: String,
    catalogue: CatalogueState,
    onClick: () -> Unit,
) {
    val rows = catalogue.rowsIn(group)
    val onPhoneCount = rows.count { it.item.isInstalled }
    SettingsLinkRow(
        label = stringResource(label),
        value =
            if (onPhoneCount == 0) stringResource(R.string.storage_none)
            else stringResource(R.string.storage_on_phone_count, onPhoneCount, rows.size),
        onClick = onClick,
        rowKey = rowKey,
        trailing = { RowSize(catalogue.spaceUsedBytesIn(group)) },
    )
}

/** One row for each kind of download that is a list of entries. */
@Composable
private fun PackListLinkRows(catalogue: CatalogueState, onOpenList: (PackListKind) -> Unit) {
    val listRows =
        listOf(
            Triple(
                R.string.storage_translations,
                PackListKind.Translations,
                SettingRowKeys.STORAGE_TRANSLATIONS,
            ),
            Triple(
                R.string.storage_tafsir,
                PackListKind.Tafsir,
                SettingRowKeys.STORAGE_TAFSIR,
            ),
            Triple(
                R.string.storage_transliteration,
                PackListKind.Transliteration,
                SettingRowKeys.STORAGE_TRANSLITERATION,
            ),
            Triple(
                R.string.storage_word_by_word,
                PackListKind.WordByWord,
                SettingRowKeys.STORAGE_WORD_BY_WORD,
            ),
            Triple(
                R.string.storage_word_audio,
                PackListKind.WordAudio,
                SettingRowKeys.STORAGE_WORD_AUDIO,
            ),
            Triple(
                R.string.storage_lesson_sounds,
                PackListKind.LessonSounds,
                SettingRowKeys.STORAGE_LESSON_SOUNDS,
            ),
            Triple(
                R.string.storage_word_roots,
                PackListKind.WordRoots,
                SettingRowKeys.STORAGE_WORD_ROOTS,
            ),
        )
    listRows.forEach { (label, kind, rowKey) ->
        StorageLinkRow(label, kind.group, rowKey, catalogue) { onOpenList(kind) }
    }
}
