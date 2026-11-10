package app.awn.quran.feature.read

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.QuranTextRepository
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.downloads.PackDownloads
import app.awn.quran.core.data.fakes.ImmediatePackWorkScheduler
import app.awn.quran.core.data.fakes.InMemoryWantedPackStore
import app.awn.quran.feature.read.quran.QuranTarget
import app.awn.quran.feature.read.quran.QuranViewModel
import app.awn.quran.feature.read.settings.PageView
import app.awn.quran.feature.read.settings.ReadSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test

/** The reader must not show what was read for a print or a setting that is no longer on screen. */
class QuranViewModelStaleDataTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val fixture = ReadFixture(ReadSettings(pageView = PageView.LineByLine))

    // The same text, except that the other print counts pages differently.
    private val otherPrint =
        object : QuranTextRepository by fixture.text {
            override suspend fun pageOf(ayah: AyahRef, script: ScriptId): Int =
                if (script == ScriptId.V1) 2 else 1

            // The fixture has layouts for two pages, so a search for a word ends there.
            override fun pageCount(script: ScriptId): Int = 2
        }

    private val gate = CompletableDeferred<Unit>()
    private val pageReads = mutableMapOf<Int, Int>()

    // The first read of page 1 waits at the gate, so a load can be left in flight.
    private val gatedText =
        object : QuranTextRepository by fixture.text {
            override suspend fun ayahsOnPage(page: Int, script: ScriptId): List<AyahRef> {
                val reads = (pageReads[page] ?: 0) + 1
                pageReads[page] = reads
                if (page == 1 && reads == 1) gate.await()
                return fixture.text.ayahsOnPage(page, script)
            }
        }

    private fun dependencies(text: QuranTextRepository) =
        ReadDependencies(
            text,
            fixture.translations,
            fixture.bookmarks,
            fixture.packs,
            fixture.progress,
            fixture.player,
            fixture.store,
            PackDownloads(InMemoryWantedPackStore(), ImmediatePackWorkScheduler(fixture.packs)),
        )

    @Test
    fun theAyahBeforeAPrintChangeIsFoundOnThePageOfTheNewPrint() = runTest {
        val model = QuranViewModel(dependencies(otherPrint), wordLanguage = "en")
        model.open(QuranTarget.Ayah(AyahRef(1, 2)))
        model.selectAdjacentAyah(-1)
        fixture.store.update { it.copy(script = ScriptId.V1) }

        model.selectAdjacentAyah(1)
        model.selectAdjacentAyah(-1)

        assertEquals(2, model.state.value.currentPage)
    }

    @Test
    fun aTextThatArrivesAfterAReloadIsDroppedAndThePageIsReadAgain() = runTest {
        val model = QuranViewModel(dependencies(gatedText), wordLanguage = "en")
        model.open(QuranTarget.Page(1))

        model.onAppLanguageChanged("bn")
        gate.complete(Unit)

        assertEquals(2, pageReads.getValue(1))
        assertNotNull(model.state.value.contents[1])
    }
}
