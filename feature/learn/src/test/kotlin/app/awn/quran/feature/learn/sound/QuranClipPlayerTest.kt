package app.awn.quran.feature.learn.sound

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordKey
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Records what a clip asks the word sound to play; each answer is set by the test. */
private class RecordingWordSound(
    private val canSoundWords: Boolean = true,
    private val hasRecitation: Boolean = true,
) : WordSound {
    val played = mutableListOf<WordKey>()
    val recitations = mutableListOf<List<WordKey>>()

    override suspend fun play(word: WordKey): Boolean {
        played += word
        return canSoundWords
    }

    override suspend fun playRecitation(ayah: AyahRef, first: Int, last: Int): Boolean {
        recitations += (first..last).map { WordKey(ayah.surah, ayah.ayah, it) }
        return hasRecitation
    }
}

class QuranClipPlayerTest {

    private val ayah = AyahRef(2, 255)

    @Test
    fun aWordIsPlayedWithTheWordSoundAndNoRecitation() = runTest {
        val sound = RecordingWordSound()

        val played = playQuranClip(QuranClip(ayah, 3, 3), sound)

        assertTrue(played)
        assertEquals(listOf(WordKey(2, 255, 3)), sound.played)
        assertTrue(sound.recitations.isEmpty())
    }

    @Test
    fun aStretchIsPlayedFromTheRecitationWhenItCan() = runTest {
        val sound = RecordingWordSound(hasRecitation = true)

        val played = playQuranClip(QuranClip(ayah, 3, 5), sound)

        assertTrue(played)
        val words = listOf(WordKey(2, 255, 3), WordKey(2, 255, 4), WordKey(2, 255, 5))
        assertEquals(listOf(words), sound.recitations)
        assertTrue(sound.played.isEmpty())
    }

    @Test
    fun aStretchFallsBackToItsWordsOneAfterAnotherWhenTheRecitationCannotPlay() = runTest {
        val sound = RecordingWordSound(hasRecitation = false)

        val played = playQuranClip(QuranClip(ayah, 3, 5), sound)

        assertTrue(played)
        assertEquals(
            listOf(WordKey(2, 255, 3), WordKey(2, 255, 4), WordKey(2, 255, 5)),
            sound.played,
        )
    }

    @Test
    fun aStretchStopsAtAWordThatCannotSoundAndSaysSo() = runTest {
        val sound = RecordingWordSound(canSoundWords = false, hasRecitation = false)

        val played = playQuranClip(QuranClip(ayah, 3, 5), sound)

        assertFalse(played)
        assertEquals(listOf(WordKey(2, 255, 3)), sound.played)
    }

    @Test
    fun aWordThatCannotSoundIsReportedNotSilent() = runTest {
        val sound = RecordingWordSound(canSoundWords = false)

        assertFalse(playQuranClip(QuranClip(ayah, 4, 4), sound))
    }
}
