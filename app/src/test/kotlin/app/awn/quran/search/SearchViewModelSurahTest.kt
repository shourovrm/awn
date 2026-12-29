package app.awn.quran.search

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.data.QuranTextRepository
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import app.awn.quran.core.data.fakes.FakeRootRepository
import app.awn.quran.core.data.fakes.FakeSearchRepository
import app.awn.quran.core.data.search.SearchHit
import app.awn.quran.core.data.search.SearchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The search screen shows the surahs whose name matches above the ayah results. */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelSurahTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun useTestMain() = Dispatchers.setMain(dispatcher)

    @After fun restoreMain() = Dispatchers.resetMain()

    private val chapters =
        listOf(
            Chapter(1, "الفاتحة", "Al-Fatihah", "আল ফাতিহা", 7, "makkah", false),
            Chapter(2, "البقرة", "Al-Baqarah", "আল বাকারা", 286, "madinah", true),
        )

    private fun viewModel() =
        SearchViewModel(
            search = FakeSearchRepository(),
            quranText = FakeQuranTextRepository(chapterList = chapters),
            script = flowOf(ScriptId.V2),
            roots = FakeRootRepository(installed = false),
        )

    @Test
    fun aSurahNameQueryListsThatSurah() =
        runTest(dispatcher) {
            val model = viewModel()
            val collector = launch { model.state.collect {} }

            model.setQuery("baqara")
            advanceUntilIdle()

            assertEquals(listOf(2), model.state.value.surahs.map { it.number })
            collector.cancel()
        }

    @Test
    fun anEmptyQueryListsNoSurah() =
        runTest(dispatcher) {
            val model = viewModel()
            val collector = launch { model.state.collect {} }

            model.setQuery("")
            advanceUntilIdle()

            assertTrue(model.state.value.surahs.isEmpty())
            collector.cancel()
        }

    @Test
    fun theStateCarriesWhetherTheHitsAreCloseMatches() =
        runTest(dispatcher) {
            val search = FakeSearchRepository(isCloseMatch = true)
            val model =
                SearchViewModel(
                    search = search,
                    quranText = FakeQuranTextRepository(chapterList = chapters),
                    script = flowOf(ScriptId.V2),
                    roots = FakeRootRepository(installed = false),
                )
            val collector = launch { model.state.collect {} }

            model.setQuery("mercyy")
            advanceUntilIdle()

            assertTrue(model.state.value.isCloseMatch)
            collector.cancel()
        }

    @Test
    fun aResultsPageIsItsPageInThePrintOnScreen() =
        runTest(dispatcher) {
            val quranText =
                object : QuranTextRepository by FakeQuranTextRepository(chapterList = chapters) {
                    override suspend fun pageOf(ayah: AyahRef, script: ScriptId): Int =
                        if (script == ScriptId.V2) 10 else 12
                }
            val hit = SearchHit(AyahRef(2, 255), SearchSource.Arabic, "text", emptyList())
            val print = MutableStateFlow(ScriptId.V1)
            val model =
                SearchViewModel(
                    FakeSearchRepository(hits = listOf(hit)),
                    quranText,
                    print,
                    FakeRootRepository(installed = false),
                )
            val collector = launch { model.state.collect {} }

            model.setQuery("baqara")
            advanceUntilIdle()

            assertEquals(12, model.state.value.rows.orEmpty().single().page)
            collector.cancel()
        }

    @Test
    fun aTypedAyahIsAPlaceWithItsPageAndSurah() =
        runTest(dispatcher) {
            val quranText =
                object : QuranTextRepository by FakeQuranTextRepository(chapterList = chapters) {
                    override suspend fun pageOf(ayah: AyahRef, script: ScriptId): Int = 42
                }
            val model =
                SearchViewModel(
                    FakeSearchRepository(),
                    quranText,
                    flowOf(ScriptId.V2),
                    FakeRootRepository(installed = false),
                )
            val collector = launch { model.state.collect {} }

            model.setQuery("2:255")
            advanceUntilIdle()

            assertEquals(
                SearchPlace(42, AyahRef(2, 255), "Al-Baqarah"),
                model.state.value.place,
            )
            collector.cancel()
        }

    @Test
    fun rowsAreCappedAtTwoHundredWhileTheCountIsNot() =
        runTest(dispatcher) {
            val hits =
                (1..250).map { SearchHit(AyahRef(2, it), SearchSource.Arabic, "text", emptyList()) }
            val quranText =
                object : QuranTextRepository by FakeQuranTextRepository(chapterList = chapters) {
                    override suspend fun pageOf(ayah: AyahRef, script: ScriptId): Int = 1
                }
            val model =
                SearchViewModel(
                    FakeSearchRepository(hits = hits),
                    quranText,
                    flowOf(ScriptId.V2),
                    FakeRootRepository(installed = false),
                )
            val collector = launch { model.state.collect {} }

            model.setQuery("text")
            advanceUntilIdle()

            assertEquals(200, model.state.value.rows.orEmpty().size)
            assertEquals(250, model.state.value.matchCount)
            collector.cancel()
        }
}
