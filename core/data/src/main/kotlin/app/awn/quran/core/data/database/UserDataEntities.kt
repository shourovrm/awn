package app.awn.quran.core.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A bookmarked mushaf page (1..604). [surah] and [ayah] are the first ayah that starts on the page
 * when it was saved; both are null for rows saved before they were stored, which keep only [page].
 */
@Entity(tableName = "bookmarked_page")
data class BookmarkedPageEntity(
    @PrimaryKey val page: Int,
    val createdAt: Long,
    val surah: Int?,
    val ayah: Int?,
)

/** A saved ayah; saving it again replaces the row. */
@Entity(tableName = "saved_ayah", primaryKeys = ["surah", "ayah"])
data class SavedAyahEntity(
    val surah: Int,
    val ayah: Int,
    val note: String?,
    val createdAt: Long,
)

/**
 * The last time a page was opened; one row per page. [surah] and [ayah] are as in
 * [BookmarkedPageEntity].
 */
@Entity(tableName = "recent_page")
data class RecentPageEntity(
    @PrimaryKey val page: Int,
    val openedAt: Long,
    val surah: Int?,
    val ayah: Int?,
)
