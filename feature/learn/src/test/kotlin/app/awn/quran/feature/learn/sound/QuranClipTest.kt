package app.awn.quran.feature.learn.sound

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuranClipTest {

    @Test
    fun aWordKeyIsOneWordOfItsAyah() {
        val clip = parseQuranClip("2:255:3")

        assertEquals(QuranClip(AyahRef(2, 255), 3, 3), clip)
        assertEquals(listOf(WordKey(2, 255, 3)), clip?.words)
        assertEquals(true, clip?.isWord)
    }

    @Test
    fun aStretchKeysTheWordsFromPToQ() {
        val clip = parseQuranClip("2:255:3-6")

        assertEquals(QuranClip(AyahRef(2, 255), 3, 6), clip)
        assertEquals(
            listOf(WordKey(2, 255, 3), WordKey(2, 255, 4), WordKey(2, 255, 5), WordKey(2, 255, 6)),
            clip?.words,
        )
        assertEquals(false, clip?.isWord)
    }

    @Test
    fun aRecordedClipIdIsNotAQuranClip() {
        assertNull(parseQuranClip("qaida-04/012"))
        assertNull(parseQuranClip("qaida-01/002+qaida-01/023"))
    }
}
