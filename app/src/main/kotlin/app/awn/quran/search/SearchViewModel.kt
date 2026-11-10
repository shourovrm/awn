package app.awn.quran.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.data.QuranTextRepository
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.search.SearchHit
import app.awn.quran.core.data.search.SearchRepository
import app.awn.quran.core.data.search.SearchResults
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

private const val TYPING_PAUSE_MILLIS = 250L
private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The most rows built for one query; the rest are counted but not turned into rows. */
private const val MAX_ROWS = 200

/** One result row: the hit with where it is in the Quran. */
data class SearchRow(val hit: SearchHit, val surahName: String, val page: Int)

/** [rows] is null until a query has been searched; an empty list means nothing matched. */
data class SearchUiState(
    val query: String = "",
    val rows: List<SearchRow>? = null,
    /** Surahs whose name or number matches [query]. */
    val surahs: List<Chapter> = emptyList(),
    /** True when nothing matched exactly and [rows] hold ayahs with a word one letter off. */
    val isCloseMatch: Boolean = false,
    /** How many ayahs matched, including those past the first [MAX_ROWS] rows. */
    val matchCount: Int = 0,
)

/** Searches while the user types, after a short pause so each letter does not start a search. */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val search: SearchRepository,
    private val quranText: QuranTextRepository,
    /** The print on screen; a result's page is its page in this print. */
    private val script: Flow<ScriptId>,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val pageCache = mutableMapOf<Pair<ScriptId, AyahRef>, Int>()

    val state: StateFlow<SearchUiState> =
        query
            .debounce(TYPING_PAUSE_MILLIS)
            .mapLatest { stateFor(it) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                SearchUiState(),
            )

    /** The text now in the search field, which is ahead of [state] by the typing pause. */
    val typedQuery: StateFlow<String> = query

    fun setQuery(newQuery: String) {
        query.value = newQuery
    }

    private suspend fun stateFor(text: String): SearchUiState {
        val surahs = surahsMatching(text, quranText.chapters())
        if (text.isBlank()) return SearchUiState(text, rows = null, surahs = surahs)
        val results = search.search(text)
        return SearchUiState(text, rowsFor(results), surahs, results.isCloseMatch, results.count)
    }

    /** The page a surah starts on, for the surah rows. */
    suspend fun firstPageOf(surah: Int): Int = pageOf(AyahRef(surah, 1))

    private suspend fun pageOf(ayah: AyahRef): Int {
        val print = script.first()
        return pageCache.getOrPut(print to ayah) { quranText.pageOf(ayah, print) }
    }

    private suspend fun rowsFor(results: SearchResults): List<SearchRow> {
        val names = quranText.chapters().associate { it.number to it.nameSimple }
        return results.hits.take(MAX_ROWS).map { hit ->
            SearchRow(
                hit = hit.withFallbackText(),
                surahName = names[hit.ayah.surah].orEmpty(),
                page = pageOf(hit.ayah),
            )
        }
    }
}
