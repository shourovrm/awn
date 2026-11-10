package app.awn.quran.feature.learn.words

import app.awn.quran.core.data.WordKey

/**
 * A word key packed into one Int, the key of a word in the learning database: surah, ayah and word
 * position in three decimal fields, so 2:255:3 is 2255003. The Quran has at most 286 ayahs and 128
 * words in an ayah, so three digits are enough for each field. [pack] refuses a larger number
 * rather than let it spill into the next field.
 */
object PackedWordKey {
    private const val FIELD_SIZE = 1_000

    fun pack(key: WordKey): Int {
        require(key.ayah < FIELD_SIZE && key.wordPosition < FIELD_SIZE) {
            "Word $key does not fit in a packed key: ayah and word position must be below $FIELD_SIZE."
        }
        return key.surah * FIELD_SIZE * FIELD_SIZE + key.ayah * FIELD_SIZE + key.wordPosition
    }

    fun unpack(packed: Int): WordKey =
        WordKey(
            surah = packed / (FIELD_SIZE * FIELD_SIZE),
            ayah = packed / FIELD_SIZE % FIELD_SIZE,
            wordPosition = packed % FIELD_SIZE,
        )
}
