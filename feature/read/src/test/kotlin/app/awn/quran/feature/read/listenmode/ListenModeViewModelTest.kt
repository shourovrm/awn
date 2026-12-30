package app.awn.quran.feature.read.listenmode

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.CatalogueGroup
import app.awn.quran.core.data.Reciter
import app.awn.quran.core.data.TranslationId
import app.awn.quran.core.data.fakes.FakeReciterRepository
import app.awn.quran.core.data.fakes.fakeCatalogueItem
import app.awn.quran.feature.read.MainDispatcherRule
import app.awn.quran.feature.read.ReadFixture
import app.awn.quran.player.PlaybackState
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ListenModeViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val fixture = ReadFixture()
    private val longAyah = AyahRef(2, 1)
    private val viewModel by lazy {
        ListenModeViewModel(fixture.dependencies).apply { refreshTranslations() }
    }
    private val state
        get() = viewModel.state.value

    init {
        // Twenty words with a stop sign after the eighth: two parts.
        fixture.text.wordsByAyah[longAyah] =
            List(20) { ReadFixture.word(2, 1, it + 1, if (it == 7) "كلمة\u06DA" else "كلمة") }
    }

    private fun play(ayah: AyahRef, word: Int?, positionMs: Long = 0, durationMs: Long? = 1_000) {
        fixture.player.currentState.value =
            PlaybackState.Playing("alafasy", ayah, word, positionMs, durationMs)
    }

    @Test
    fun withNoAudioItStartsFromTheFirstAyahOfThePage() {
        var started: AyahRef? = null
        viewModel.open(page = 1) { started = it }

        assertEquals(AyahRef(1, 1), started)
        assertEquals(AyahRef(1, 1), state.shown?.ayah)
    }

    @Test
    fun audioThatPlaysIsNotStartedAgain() {
        play(longAyah, word = 1)
        var started: AyahRef? = null
        viewModel.open(page = 1) { started = it }

        assertNull(started)
        assertEquals(longAyah, state.shown?.ayah)
        assertTrue(state.isPlaying)
    }

    @Test
    fun thePartFollowsTheRecitedWordAndStaysInASilence() {
        play(longAyah, word = 3)
        viewModel.open(page = 2) {}
        assertEquals(0, state.part)

        play(longAyah, word = 9)
        assertEquals(1, state.part)
        assertEquals(9, state.recitedWord)

        play(longAyah, word = null, positionMs = 10)
        assertEquals(1, state.part)
        assertNull(state.recitedWord)
    }

    @Test
    fun withoutWordTimingsThePartFollowsTheTimePlayed() {
        play(longAyah, word = null, positionMs = 100)
        viewModel.open(page = 2) {}
        assertEquals(0, state.part)

        play(longAyah, word = null, positionMs = 900)
        assertEquals(1, state.part)
    }

    @Test
    fun theTranslationCanBeTurnedOff() {
        play(AyahRef(1, 1), word = 1)
        viewModel.open(page = 1) {}
        assertEquals(TranslationId("en_saheeh"), state.translation)
        assertEquals(listOf("In the name of Allah"), state.shown?.translations)

        viewModel.updateSettings { it.copy(showListenTranslation = false) }
        assertNull(state.translation)
        assertEquals(emptyList<String>(), state.shown?.translations)
    }

    private fun viewModelWithTimings(isMetered: Boolean): ListenModeViewModel {
        val reciters = FakeReciterRepository()
        reciters.reciterList +=
            Reciter("alafasy", "Alafasy", "", null, wordByWord = true, timingPack = "timings")
        fixture.packs.catalogueItems +=
            fakeCatalogueItem("timings", group = CatalogueGroup.WordAudio, language = null)
        return ListenModeViewModel(
            fixture.dependencies.copy(
                reciters = reciters,
                selectedReciterId = flowOf("alafasy"),
                isNetworkMetered = { isMetered },
            ),
        )
    }

    @Test
    fun theWordTimingsDownloadByThemselvesOnAnUnmeteredNetwork() {
        val model = viewModelWithTimings(isMetered = false)

        assertEquals(true, model.state.value.wordTimings?.item?.isInstalled)
    }

    @Test
    fun onAMeteredNetworkTheWordTimingsWaitForTheSwitch() {
        val model = viewModelWithTimings(isMetered = true)
        assertEquals(false, model.state.value.wordTimings?.item?.isInstalled)

        model.colourRecitedWord(true)

        assertEquals(true, model.state.value.wordTimings?.item?.isInstalled)
    }

    @Test
    fun theLastAyahStaysWhenTheAudioEnds() {
        play(AyahRef(1, 1), word = 1)
        viewModel.open(page = 1) {}
        runBlocking { fixture.player.stop() }

        assertEquals(AyahRef(1, 1), state.shown?.ayah)
        assertFalse(state.hasAudio)
    }
}
