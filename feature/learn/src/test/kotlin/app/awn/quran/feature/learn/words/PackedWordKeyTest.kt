package app.awn.quran.feature.learn.words

import app.awn.quran.core.data.WordKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PackedWordKeyTest {

    @Test
    fun aKeyUnpacksToTheKeyItWasPackedFrom() {
        for (key in listOf(WordKey(1, 1, 1), WordKey(114, 6, 3), WordKey(2, 255, 3))) {
            assertEquals(key, PackedWordKey.unpack(PackedWordKey.pack(key)))
        }
    }

    @Test
    fun theFieldsAreDecimalDigitsOfSurahAyahAndPosition() {
        assertEquals(2_255_003, PackedWordKey.pack(WordKey(2, 255, 3)))
    }

    @Test
    fun theLargestKeyOfTheQuranFitsAnInt() {
        val largest = WordKey(114, 286, 128)

        assertEquals(114_286_128, PackedWordKey.pack(largest))
        assertEquals(largest, PackedWordKey.unpack(PackedWordKey.pack(largest)))
    }

    @Test
    fun aKeyWhoseAyahOrPositionDoesNotFitItsFieldIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            PackedWordKey.pack(WordKey(2, 1000, 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            PackedWordKey.pack(WordKey(2, 1, 1000))
        }
    }
}
