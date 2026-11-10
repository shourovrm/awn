package app.awn.quran.core.data

import kotlinx.coroutines.flow.Flow

/**
 * Timestamps are epoch milliseconds. [firstAyah] is the first ayah that starts on [page] when it
 * was saved, or null for a row saved before that was stored; see `savedPageIn`.
 */
data class Bookmark(val page: Int, val createdAt: Long, val firstAyah: AyahRef?)

data class SavedAyah(val ayah: AyahRef, val note: String?, val createdAt: Long)

data class RecentPage(val page: Int, val openedAt: Long, val firstAyah: AyahRef?)

interface BookmarkRepository {

    /** Emits the bookmarked pages, newest first, again after every change. */
    fun bookmarks(): Flow<List<Bookmark>>

    /**
     * Adds the bookmark for [page], or removes it when it exists. [firstAyah] is the first ayah
     * that starts on [page] now, or null when the print cannot say.
     */
    suspend fun toggleBookmark(page: Int, firstAyah: AyahRef?)

    /** Emits the saved ayahs, newest first, again after every change. */
    fun savedAyahs(): Flow<List<SavedAyah>>

    /** Saves [ayah] with an optional [note]; saving an ayah again replaces its note. */
    suspend fun saveAyah(ayah: AyahRef, note: String?)

    suspend fun removeSavedAyah(ayah: AyahRef)

    /** Emits the recently opened pages, most recent first, one entry per page. */
    fun recentPages(): Flow<List<RecentPage>>

    /** Records that [page] was opened; [firstAyah] is as in [toggleBookmark]. */
    suspend fun recordPageOpened(page: Int, firstAyah: AyahRef?)

    /** Returns bookmarks, saved ayahs and recent pages as one JSON document. */
    suspend fun exportJson(): String

    /**
     * Merges the document written by [exportJson] into the stored data; throws on malformed input.
     */
    suspend fun importJson(json: String)
}
