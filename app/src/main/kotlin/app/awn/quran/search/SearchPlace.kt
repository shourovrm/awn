package app.awn.quran.search

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter

/** A place the user typed by number: a [page], or an [ayah] on that page. */
data class SearchPlace(val page: Int, val ayah: AyahRef?, val surahName: String)

// \p{Nd} also matches Arabic-Indic and Bangla digits, which toInt reads.
private val pagePattern = Regex("""\p{Nd}+""")
private val ayahPattern = Regex("""(\p{Nd}+)\s*[:.\s-]\s*(\p{Nd}+)""")

/** The page number [query] is, or null when it is not a page from 1 to [pageCount]. */
internal fun pageNumberIn(query: String, pageCount: Int): Int? =
    query.trim().takeIf { pagePattern.matches(it) }?.toIntOrNull()?.takeIf { it in 1..pageCount }

/** The ayah [query] names, such as "2:255", or null when the Quran has no such ayah. */
internal fun ayahReferenceIn(query: String, chapters: List<Chapter>): AyahRef? {
    val match = ayahPattern.matchEntire(query.trim()) ?: return null
    val (surah, ayah) = match.groupValues.drop(1).map { it.toIntOrNull() ?: 0 }
    val versesCount = chapters.firstOrNull { it.number == surah }?.versesCount ?: 0
    return if (ayah in 1..versesCount) AyahRef(surah, ayah) else null
}
