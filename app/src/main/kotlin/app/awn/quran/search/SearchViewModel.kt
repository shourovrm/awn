package app.awn.quran.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.data.QuranTextRepository
import app.awn.quran.core.data.RootRepository
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.rootLettersKey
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

/** A typed query is a root when it has this many letters. */
private val rootLetterCount = 3..4

/** The Arabic letters, from hamza to ya; a root query is written in these only. */
private val arabicLetters = 'ء'..'ي'

/** One result row: the hit with where it is in the Quran. */
data class SearchRow(val hit: SearchHit, val surahName: String, val page: Int)

/** The root row: [root], and [page], the page of its first ayah, where Back from its page leads. */
data class SearchRoot(val root: WordRoot, val page: Int)

/** [rows] is null until a query has been searched; an empty list means nothing matched. */
data class SearchUiState(
    val query: String = "",
    val rows: List<SearchRow>? = null,
    /** The page or ayah that [query] names by number; its row comes first. */
    val place: SearchPlace? = null,
    /** Surahs whose name or number matches [query]. */
    val surahs: List<Chapter> = emptyList(),
    /** True when nothing matched exactly and [rows] hold ayahs with a word one letter off. */
    val isCloseMatch: Boolean = false,
    /** How many ayahs matched, including those past the first [MAX_ROWS] rows. */
    val matchCount: Int = 0,
    /** The root that [query] spells, when the Word roots pack is installed; its row comes first. */
    val root: SearchRoot? = null,
)

/** Searches while the user types, after a short pause so each letter does not start a search. */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val search: SearchRepository,
    private val quranText: QuranTextRepository,
    /** The print on screen; a result's page is its page in this print. */
    private val script: Flow<ScriptId>,
    private val roots: RootRepository,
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
        val place = placeOf(text)
        val results = search.search(text)
        val root = rootOfQuery(text)
        return when {
            place != null -> SearchUiState(text, emptyList(), place, surahs)
            root != null -> rootState(text, root, results, surahs)
            else ->
                SearchUiState(
                    query = text,
                    rows = rowsFor(results.hits.take(MAX_ROWS), surahNames()),
                    surahs = surahs,
                    isCloseMatch = results.isCloseMatch,
                    matchCount = results.count,
                )
        }
    }

    /** The page or ayah that the typed text names by number. */
    private suspend fun placeOf(text: String): SearchPlace? {
        val print = script.first()
        val ayah = ayahReferenceIn(text, quranText.chapters())
        val page =
            if (ayah != null) pageOf(ayah)
            else pageNumberIn(text, quranText.pageCount(print)) ?: return null
        val surah = ayah?.surah ?: quranText.ayahsOnPage(page, print).first().surah
        return SearchPlace(page, ayah, surahNames().getValue(surah))
    }

    /** The page a surah starts on, for the surah rows. */
    suspend fun firstPageOf(surah: Int): Int = pageOf(AyahRef(surah, 1))

    private suspend fun pageOf(ayah: AyahRef): Int {
        val print = script.first()
        return pageCache.getOrPut(print to ayah) { quranText.pageOf(ayah, print) }
    }

    /** The root the typed text spells: three or four Arabic letters that a root has. */
    private suspend fun rootOfQuery(text: String): WordRoot? {
        val letters = rootLettersKey(text)
        if (letters.length !in rootLetterCount || !letters.all { it in arabicLetters }) return null
        return roots.rootByLetters(text)
    }

    /** The root row, then the ayahs that hold a word of [root], then the other matches. */
    private suspend fun rootState(
        text: String,
        root: WordRoot,
        results: SearchResults,
        surahs: List<Chapter>,
    ): SearchUiState {
        // Every root in the pack has words, so it has a first ayah.
        val ayahs = roots.ayahsOfRoot(root.id)
        val names = surahNames()
        val rootRows = rootAyahRows(ayahs.take(MAX_ROWS), root.id, names)
        val listed = ayahs.toSet()
        val others = results.hits.filter { it.ayah !in listed }
        return SearchUiState(
            query = text,
            rows = rootRows + rowsFor(others.take(MAX_ROWS - rootRows.size), names),
            surahs = surahs,
            isCloseMatch = results.isCloseMatch && others.isNotEmpty(),
            matchCount = ayahs.size + others.size,
            root = SearchRoot(root, pageOf(ayahs.first())),
        )
    }

    /** The rows of [ayahs], each with the words of [rootId] marked. */
    private suspend fun rootAyahRows(
        ayahs: List<AyahRef>,
        rootId: Int,
        names: Map<Int, String>,
    ): List<SearchRow> = ayahs.map { ayah ->
        val words = quranText.wordsOfAyah(ayah)
        val rootWords = roots.wordsOfRootIn(rootId, ayah).toSet()
        val marked = words.indices.filter { words[it].key in rootWords }.toSet()
        SearchRow(
            hit = wordsHit(ayah, words.map { it.textUthmani }, marked),
            surahName = names[ayah.surah].orEmpty(),
            page = pageOf(ayah),
        )
    }

    private suspend fun rowsFor(hits: List<SearchHit>, names: Map<Int, String>): List<SearchRow> =
        hits.map { hit ->
            SearchRow(
                hit = hit.withFallbackText(),
                surahName = names[hit.ayah.surah].orEmpty(),
                page = pageOf(hit.ayah),
            )
        }

    private suspend fun surahNames(): Map<Int, String> =
        quranText.chapters().associate { it.number to it.nameSimple }
}
