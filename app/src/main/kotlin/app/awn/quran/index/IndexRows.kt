package app.awn.quran.index

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.awn.quran.R
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.ui.components.AwnListBand
import app.awn.quran.core.ui.components.AwnListRow
import java.text.NumberFormat

private const val MAKKAH = "makkah"
private const val DETAIL_SEPARATOR = ", "

/** Draws one row of the Surahs or Juz list. */
@Composable
internal fun IndexRowItem(
    row: IndexRow,
    meanings: SurahMeanings,
    showMeaning: Boolean,
    onOpen: (page: Int) -> Unit,
) {
    when (row) {
        is JuzHeading ->
            AwnListBand(
                title = stringResource(R.string.index_juz_header, row.juz),
                end = pageNumber(row.startPage),
            )
        is SurahRow ->
            AwnListRow(
                number = row.chapter.number,
                title = row.chapter.nameSimple,
                detail = surahDetail(row.chapter, if (showMeaning) meanings else null),
                end = pageNumber(row.page),
                onClick = { onOpen(row.page) },
            )
        is JuzStartRow ->
            AwnListRow(
                title = stringResource(R.string.index_juz_header, row.juz),
                detail =
                    stringResource(
                        R.string.index_ayah_reference,
                        row.chapter.nameSimple,
                        row.startAyah.surah,
                        row.startAyah.ayah,
                    ),
                end = pageNumber(row.page),
                onClick = { onOpen(row.page) },
            )
    }
}

/** "Makki, 7 ayahs", after the meaning of the name when [meanings] is given. */
@Composable
private fun surahDetail(chapter: Chapter, meanings: SurahMeanings?): String {
    val place =
        stringResource(
            if (chapter.revelationPlace == MAKKAH) R.string.index_makki else R.string.index_madani,
        )
    val ayahs =
        pluralStringResource(
            R.plurals.index_ayah_count,
            chapter.versesCount,
            chapter.versesCount,
        )
    return listOfNotNull(meanings?.of(chapter), place, ayahs).joinToString(DETAIL_SEPARATOR)
}

internal fun pageNumber(page: Int): String = NumberFormat.getIntegerInstance().format(page)
