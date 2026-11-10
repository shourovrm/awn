package app.awn.quran.core.data.bookmarks

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.QuranTextRepository
import app.awn.quran.core.data.ScriptId

/**
 * The page a saved page is on in [script] now. A row saved with its first ayah follows that ayah,
 * so a print with other page numbers opens the same text. A row without one, or an ayah the print
 * cannot place, keeps the saved page number.
 */
suspend fun QuranTextRepository.savedPageIn(
    savedPage: Int,
    firstAyah: AyahRef?,
    script: ScriptId,
): Int = firstAyah?.let { pageOfOrNull(it, script) } ?: savedPage

/**
 * The first ayah whose first word is on [page] in [script], or null when no ayah starts there or
 * the print cannot say. An ayah that began on the page before is not used: its page is the earlier
 * one.
 */
suspend fun QuranTextRepository.firstAyahStartingOn(page: Int, script: ScriptId): AyahRef? =
    ayahsOnPageOrNull(page, script)?.firstOrNull { pageOfOrNull(it, script) == page }

/** The page of [ayah] in [script], or null when the print cannot place it. */
suspend fun QuranTextRepository.pageOfOrNull(ayah: AyahRef, script: ScriptId): Int? =
    unlessPrintCannotRead {
        pageOf(ayah, script)
    }

/** The ayahs on [page] in [script], or null when the print cannot say. */
suspend fun QuranTextRepository.ayahsOnPageOrNull(page: Int, script: ScriptId): List<AyahRef>? =
    unlessPrintCannotRead {
        ayahsOnPage(page, script)
    }

// A print whose pack is missing, whose page is out of range, or which has no page table cannot
// answer; the callers then use what they already have instead of failing the screen.
private inline fun <T> unlessPrintCannotRead(read: () -> T): T? =
    try {
        read()
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    } catch (_: UnsupportedOperationException) {
        null
    }
