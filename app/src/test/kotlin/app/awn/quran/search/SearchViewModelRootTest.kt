package app.awn.quran.search

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.data.RootRepository
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.Word
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import app.awn.quran.core.data.fakes.FakeRootRepository
import app.awn.quran.core.data.fakes.FakeSearchRepository
import app.awn.quran.core.data.search.SearchHit
import app.awn.quran.core.data.search.SearchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * A query that spells a root shows the root row, then the ayahs that hold a word of the root with
 * those words marked, then the other matches of the query once each.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelRootTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun useTestMain() = Dispatchers.setMain(dispatcher)

    @After fun restoreMain() = Dispatchers.resetMain()

    private val chapters =
        listOf(
            Chapter(1, "الفاتحة", "Al-Fatihah", "আল ফাতিহা", 7, "makkah", false),
            Chapter(2, "البقرة", "Al-Baqarah", "আল বাকারা", 286, "madinah", true),
        )

    private val mercy = WordRoot(1356, "ر ح م", 3)

    private val words =
        mapOf(
            AyahRef(1, 2) to listOf(word(1, 2, 1, "رحم"), word(1, 2, 2, "حمد")),
            AyahRef(2, 3) to listOf(word(2, 3, 1, "رحم"), word(2, 3, 2, "ربي")),
            AyahRef(5, 1) to listOf(word(5, 1, 1, "رحم")),
            AyahRef(7, 151) to listOf(word(7, 151, 1, "حمد"), word(7, 151, 2, "ربي")),
        )

    private fun word(surah: Int, ayah: Int, position: Int, text: String) =
        Word(WordKey(surah, ayah, position), text, null, null)

    private val rootsByWord =
        mutableMapOf(
            WordKey(1, 2, 1) to mercy,
            WordKey(2, 3, 1) to mercy,
            WordKey(5, 1, 1) to mercy,
        )

    /** Ordinary matches of any query: 2:3, which the root also lists, and 7:151. */
    private val ordinaryHits =
        listOf(
            SearchHit(AyahRef(2, 3), SearchSource.Arabic, "رحم ربي", listOf(0 until 3)),
            SearchHit(AyahRef(7, 151), SearchSource.Arabic, "حمد ربي", listOf(0 until 3)),
        )

    private fun viewModel(roots: RootRepository): SearchViewModel {
        val quranText =
            FakeQuranTextRepository(
                chapterList = chapters,
                wordsByAyah = words.toMutableMap(),
                pageByAyah =
                    mutableMapOf(
                        AyahRef(1, 2) to 1,
                        AyahRef(2, 3) to 2,
                        AyahRef(5, 1) to 5,
                        AyahRef(7, 151) to 7,
                    ),
            )
        return SearchViewModel(
            search = FakeSearchRepository(hits = ordinaryHits),
            quranText = quranText,
            script = flowOf(ScriptId.V2),
            roots = roots,
        )
    }

    @Test
    fun aRootQueryListsTheRootThenItsAyahsThenTheOtherMatchesOnce() =
        runTest(dispatcher) {
            val model = viewModel(FakeRootRepository(rootsByWord = rootsByWord))
            val collector = launch { model.state.collect {} }

            model.setQuery("رحم")
            advanceUntilIdle()

            val state = model.state.value
            assertEquals(mercy, state.root?.root)
            assertEquals(1, state.root?.page)
            assertEquals(
                listOf(AyahRef(1, 2), AyahRef(2, 3), AyahRef(5, 1), AyahRef(7, 151)),
                state.rows.orEmpty().map { it.hit.ayah },
            )
            assertEquals(4, state.matchCount)
            collector.cancel()
        }

    @Test
    fun theRootWordsAreMarkedInTheirAyahs() =
        runTest(dispatcher) {
            val model = viewModel(FakeRootRepository(rootsByWord = rootsByWord))
            val collector = launch { model.state.collect {} }

            model.setQuery("رحم")
            advanceUntilIdle()

            val rows = model.state.value.rows.orEmpty()
            assertEquals("رحم حمد", rows[0].hit.text)
            assertEquals(listOf(0 until 3), rows[0].hit.matches)
            assertEquals(listOf(0 until 3), rows[2].hit.matches)
            collector.cancel()
        }

    @Test
    fun aQueryThatIsNotARootIsSearchedAsBefore() =
        runTest(dispatcher) {
            val model = viewModel(FakeRootRepository(rootsByWord = rootsByWord))
            val collector = launch { model.state.collect {} }

            model.setQuery("ربي")
            advanceUntilIdle()

            val state = model.state.value
            assertNull(state.root)
            assertEquals(
                listOf(AyahRef(2, 3), AyahRef(7, 151)),
                state.rows.orEmpty().map { it.hit.ayah },
            )
            collector.cancel()
        }

    @Test
    fun withoutTheRootsPackARootQueryIsSearchedAsBefore() =
        runTest(dispatcher) {
            val model = viewModel(FakeRootRepository(installed = false, rootsByWord = rootsByWord))
            val collector = launch { model.state.collect {} }

            model.setQuery("رحم")
            advanceUntilIdle()

            val state = model.state.value
            assertNull(state.root)
            assertEquals(
                listOf(AyahRef(2, 3), AyahRef(7, 151)),
                state.rows.orEmpty().map { it.hit.ayah },
            )
            assertEquals(2, state.matchCount)
            collector.cancel()
        }
}
