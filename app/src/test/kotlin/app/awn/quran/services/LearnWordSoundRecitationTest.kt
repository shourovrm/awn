package app.awn.quran.services

import app.awn.quran.core.data.AyahAudio
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Reciter
import app.awn.quran.core.data.WordTiming
import app.awn.quran.core.data.downloads.CatalogueModel
import app.awn.quran.core.data.downloads.PackDownloads
import app.awn.quran.core.data.fakes.FakePackRepository
import app.awn.quran.core.data.fakes.FakeReciterRepository
import app.awn.quran.core.data.fakes.InMemoryWantedPackStore
import app.awn.quran.core.data.fakes.RecordingPackWorkScheduler
import app.awn.quran.player.fakes.FakeAudioPlayer
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A phrase tile plays one stretch of a recitation. The listening reciter often has no word timings,
 * and the tile then fell back to separate word clips with breaks between them.
 */
class LearnWordSoundRecitationTest {

    private val ayah = AyahRef(1, 4)
    private val player = FakeAudioPlayer()
    private val reciters = FakeReciterRepository()

    private fun reciter(id: String, timingPack: String?) =
        Reciter(
            id = id,
            name = id,
            surahUrlPattern = "",
            ayahUrlPattern = null,
            wordByWord = timingPack != null,
            timingPack = timingPack,
        )

    private fun timed(reciterId: String) {
        reciters.audio[reciterId to ayah] =
            AyahAudio(
                ayah,
                "https://example.org/$reciterId.mp3",
                null,
                listOf(WordTiming(1, 0, 900)),
            )
    }

    private fun TestScope.sound(listening: String) =
        LearnWordSound(
            reciters = reciters,
            audioPlayer = player,
            listeningReciterId = flowOf(listening),
            chosenWordReciterId = flowOf(null),
            catalogue =
                CatalogueModel(
                    FakePackRepository(),
                    PackDownloads(InMemoryWantedPackStore(), RecordingPackWorkScheduler()),
                    backgroundScope,
                ),
        )

    @Test
    fun aListeningReciterWithoutTimingsLeavesTheStretchToTheWordReciter() = runTest {
        reciters.reciterList += reciter("minshawi", timingPack = null)
        reciters.reciterList += reciter("words", timingPack = "timings-words")
        timed("words")

        val sounded = sound(listening = "minshawi").playRecitation(ayah, 1, 3)

        assertTrue(sounded)
        assertEquals(listOf(Triple("words", ayah, 1..3)), player.wordRangeCalls)
    }

    @Test
    fun aListeningReciterWithTimingsPlaysItsOwnStretch() = runTest {
        reciters.reciterList += reciter("listening", timingPack = "timings-listening")
        reciters.reciterList += reciter("words", timingPack = "timings-words")
        timed("listening")
        timed("words")

        sound(listening = "listening").playRecitation(ayah, 1, 3)

        assertEquals(listOf(Triple("listening", ayah, 1..3)), player.wordRangeCalls)
    }
}
