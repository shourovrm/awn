package app.awn.quran.player

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.fakes.FakeReciterRepository
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Playback of a reciter whose audio is one mp3 per surah. Ayah 1:2 of the fixture starts at 8000 ms
 * and ends at 12000 ms of the surah file; its clip starts at 7900 ms of that file.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WindowedPlaybackTest {

    @get:Rule val folder = TemporaryFolder()

    private val engine = FakePlaybackEngine()

    private fun TestScope.controller(
        reciters: FakeReciterRepository = fakeWindowedReciters(),
    ): PlaybackController =
        PlaybackController(
            engine = engine,
            resolver =
                ReciterAudioResolver(
                    reciters,
                    LocalAudioStore(folder.root),
                    fakeQuranText(),
                ),
            playlistBuilder = PlaylistBuilder(fakeQuranText()),
            scope = backgroundScope,
            clockMs = { testScheduler.currentTime },
        )

    @Test
    fun onlyTheBytesOfTheAyahPlayFromItsStartToItsEnd() = runTest {
        controller().play("windowed", AyahRef(1, 2), AyahRef(1, 2))

        val start = engine.starts.single()
        assertEquals(100L, start.startMs)
        assertEquals(4_100L, start.stopAtMs)
        assertEquals("windowed/001002.mp3", start.source.localKey)
        assertEquals(WINDOWED_SURAH_ONE_URL, start.source.url)
        assertEquals(ByteRange(64_000, 95_999), start.source.byteRange)
    }

    @Test
    fun lastAyahOfTheSurahHasNoStop() = runTest {
        controller().play("windowed", AyahRef(1, 3), AyahRef(1, 3))

        assertEquals(100L, engine.starts.single().startMs)
        assertNull(engine.starts.single().stopAtMs)
    }

    @Test
    fun perAyahReciterStillPlaysFromZeroWithNoStop() = runTest {
        controller().play("alafasy", AyahRef(1, 2), AyahRef(1, 2))

        assertEquals(0L, engine.starts.single().startMs)
        assertNull(engine.starts.single().stopAtMs)
    }

    @Test
    fun wordWindowOfAClipIsMovedBackByTheClipStart() = runTest {
        // Word 1 of 1:2 is at 8100-8500 ms of the surah file, so 200-600 ms of its clip.
        controller().playWord("windowed", AyahRef(1, 2), 1)

        assertEquals(200L, engine.starts.single().startMs)
        assertEquals(600L, engine.starts.single().stopAtMs)
    }

    @Test
    fun highlightedWordFollowsTheClipPosition() = runTest {
        val controller = controller()
        controller.play("windowed", AyahRef(1, 2), AyahRef(1, 2))

        // 700 ms into the clip is inside word 2 (8600-9000 ms of the surah file).
        engine.position = 700
        advanceTimeBy(60)

        assertEquals(2, (controller.state.value as PlaybackState.Playing).wordPosition)
    }

    @Test
    fun pauseAfterAyahLastsTheAyahsOwnLengthNotTheClipsOffset() = runTest {
        val controller = controller()
        controller.setOptions(PlaybackOptions(pauseAfterAyah = PauseAfterAyah.Once))
        controller.play("windowed", AyahRef(1, 1), AyahRef(1, 2))

        engine.listener!!.onEnded()
        runCurrent()
        assertEquals(1, engine.starts.size)
        advanceTimeBy(3_999)
        assertEquals(1, engine.starts.size)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(2, engine.starts.size)
    }

    @Test
    fun theNextAyahIsPreparedSoThatItStartsWithoutAWait() = runTest {
        controller().play("windowed", AyahRef(1, 1), AyahRef(1, 2))
        runCurrent()

        assertEquals("windowed/001002.mp3", engine.preparedNext.last()?.localKey)
    }

    @Test
    fun theAddressOfTheMediaItemCarriesTheBytesToPlay() {
        val source = AudioSource("https://x.org/002.mp3", "windowed/002001.mp3", "", "")
        val middle = source.copy(byteRange = ByteRange(1_000, 1_999))
        val last = source.copy(byteRange = ByteRange(2_000, null))

        assertEquals("https://x.org/002.mp3", mediaUriOf(source))
        assertEquals("https://x.org/002.mp3#bytes=1000-1999", mediaUriOf(middle))
        assertNull(byteRangeIn(mediaUriOf(source)))
        assertEquals(middle.byteRange, byteRangeIn(mediaUriOf(middle)))
        assertEquals(last.byteRange, byteRangeIn(mediaUriOf(last)))
    }

    @Test
    fun positionAndLengthAreThoseOfTheAyahNotOfTheSurahFile() = runTest {
        val controller = controller()
        controller.play("windowed", AyahRef(1, 2), AyahRef(1, 2))

        engine.position = 1_100
        advanceTimeBy(60)

        val playing = controller.state.value as PlaybackState.Playing
        assertEquals(1_000L, playing.positionMs)
        assertEquals(4_000L, playing.durationMs)
    }

    @Test
    fun ayahTimesAreFetchedBeforeTheFirstAyahPlays() = runTest {
        val reciters = fakeWindowedReciters()
        val timedAudio = reciters.audio.toMap()
        reciters.audio.clear()
        reciters.onInstallAyahTimes = { reciters.audio += timedAudio }

        controller(reciters).play("windowed", AyahRef(1, 2), AyahRef(1, 2))

        assertEquals(ByteRange(64_000, 95_999), engine.starts.single().source.byteRange)
    }

    @Test
    fun failedAyahTimesShowAnErrorAndPlayNothing() = runTest {
        val reciters = fakeWindowedReciters()
        reciters.onInstallAyahTimes = { throw IOException("offline") }
        val controller = controller(reciters)

        controller.play("windowed", AyahRef(1, 2), AyahRef(1, 2))

        assertTrue(controller.state.value is PlaybackState.Error)
        assertTrue(engine.starts.isEmpty())
    }

    @Test
    fun missingAyahTimesNeverPlayTheSurahFromItsStart() = runTest {
        val reciters = fakeWindowedReciters()
        reciters.audio.clear()
        val controller = controller(reciters)

        controller.play("windowed", AyahRef(1, 2), AyahRef(1, 2))

        assertTrue(controller.state.value is PlaybackState.Error)
        assertTrue(engine.starts.isEmpty())
    }

    @Test
    fun noBasmalahIsAddedWhenTheAyahFilesHoldIt() = runTest {
        val reciter =
            windowedReciter.copy(
                id = "ayahfiles",
                ayahUrlPattern = "a{SSS}{AAA}",
                timingPack = null,
            )
        val reciters = FakeReciterRepository(reciterList = mutableListOf(reciter))
        val resolver = ReciterAudioResolver(reciters, LocalAudioStore(folder.root))

        assertNull(resolver.resolveBasmalah("ayahfiles", before = AyahRef(2, 1)))
    }

    @Test
    fun noBasmalahIsAddedBecauseAyahOneOfASurahFileHoldsIt() = runTest {
        val reciters = fakeWindowedReciters()
        val surahTwo = AyahRef(2, 1)
        reciters.audio["windowed" to surahTwo] =
            checkNotNull(reciters.audio["windowed" to AyahRef(1, 2)]).copy(ayah = surahTwo)

        controller(reciters).play("windowed", surahTwo, surahTwo)
        engine.listener!!.onEnded()
        runCurrent()

        assertEquals(1, engine.starts.size)
    }
}
